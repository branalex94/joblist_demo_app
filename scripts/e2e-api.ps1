<#
.SYNOPSIS
    Recorre de extremo a extremo los flujos del MVP contra la API levantada con Docker Compose.

.DESCRIPTION
    Registro, verificación, publicación, moderación, verificación de empresa, postulación,
    revelación de contacto, reportes, suspensión, apelación y cierre de sesión, con casos
    permitidos y denegados. Solo para el perfil `local`: lee los códigos de verificación del
    log del backend y promueve una cuenta a ADMIN directamente en la base de datos.

    Con -VerifyPersistence reinicia el stack (`docker compose down` + `up -d`) y comprueba que
    cuentas y ofertas se conservan.

.EXAMPLE
    docker compose up -d --build
    .\scripts\e2e-api.ps1 -VerifyPersistence
#>
param(
    [string]$ApiUrl = 'http://localhost:8080/api',
    [string]$DbUser = 'postgres',
    [string]$DbName = 'bolsa_trabajo',
    [switch]$VerifyPersistence
)

$ErrorActionPreference = 'Stop'
$script:passed = 0
$script:failed = 0
$password = 'E2e-Password-123'
$runId = Get-Random -Minimum 100000 -Maximum 999999
$startedAt = (Get-Date).ToUniversalTime().ToString('yyyy-MM-ddTHH:mm:ssZ')

function Invoke-Api {
    param([string]$Method, [string]$Path, $Body = $null, [string]$Token = $null)
    $headers = @{}
    if ($Token) { $headers['Authorization'] = "Bearer $Token" }
    $params = @{ Method = $Method; Uri = "$ApiUrl$Path"; Headers = $headers; UseBasicParsing = $true }
    if ($null -ne $Body) {
        $params['Body'] = [System.Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json -Depth 5))
        $params['ContentType'] = 'application/json; charset=utf-8'
    }
    try {
        $response = Invoke-WebRequest @params
        $envelope = if ($response.Content) { $response.Content | ConvertFrom-Json } else { $null }
        # Toda respuesta trae el sobre ApiResponse: Body es su `data`, Envelope el sobre completo y Code su `code`.
        $data = if ($null -ne $envelope -and $envelope.PSObject.Properties['data']) { $envelope.data } else { $envelope }
        return [pscustomobject]@{ Status = [int]$response.StatusCode; Body = $data; Envelope = $envelope; Code = $envelope.code; Raw = $response.Content }
    } catch {
        $status = if ($_.Exception.Response) { [int]$_.Exception.Response.StatusCode } else { 0 }
        $raw = if ($_.ErrorDetails -and $_.ErrorDetails.Message) { $_.ErrorDetails.Message } else { $null }
        if (-not $raw -and $_.Exception.Response) {
            # Windows PowerShell 5.1 no rellena ErrorDetails: el cuerpo del error se lee del flujo de la respuesta.
            try { $raw = (New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())).ReadToEnd() } catch { $raw = $null }
        }
        $envelope = $null
        try { if ($raw) { $envelope = $raw | ConvertFrom-Json } } catch { $envelope = $null }
        return [pscustomobject]@{ Status = $status; Body = $null; Envelope = $envelope; Code = $envelope.code; Raw = $raw }
    }
}

function Assert-Status {
    param([string]$Name, $Result, [int[]]$Expected)
    if ($Expected -contains $Result.Status) {
        $script:passed++
        Write-Host "  [OK]   $Name ($($Result.Status))" -ForegroundColor Green
    } else {
        $script:failed++
        Write-Host "  [FAIL] $Name -> esperado $($Expected -join '/'), obtenido $($Result.Status) $($Result.Raw)" -ForegroundColor Red
    }
}

function Assert-True {
    param([string]$Name, [bool]$Condition, [string]$Detail = '')
    if ($Condition) {
        $script:passed++
        Write-Host "  [OK]   $Name" -ForegroundColor Green
    } else {
        $script:failed++
        Write-Host "  [FAIL] $Name $Detail" -ForegroundColor Red
    }
}

function Get-VerificationCode {
    param([string]$Phone)
    $pattern = 'VERIFICATION_CODE phone=' + [regex]::Escape($Phone) + ' code=(\d{6})'
    for ($attempt = 0; $attempt -lt 10; $attempt++) {
        $logs = docker compose logs backend --since $startedAt 2>$null
        $found = $logs | Select-String -Pattern $pattern | Select-Object -Last 1
        if ($found) { return $found.Matches[0].Groups[1].Value }
        Start-Sleep -Seconds 1
    }
    throw "No se encontró el código de verificación de $Phone en el log del backend"
}

function New-VerifiedAccount {
    param([string]$Name, [string]$Suffix)
    $phone = "+57300$runId$Suffix"
    $register = Invoke-Api POST '/auth/register' @{ fullName = $Name; phone = $phone; password = $password; termsAccepted = $true }
    Assert-Status "Registro de $Name" $register 201
    $pendingLogin = Invoke-Api POST '/auth/login' @{ phone = $phone; password = $password }
    Assert-Status "Login de $Name sin verificar es rechazado" $pendingLogin 401
    $wrongCode = Invoke-Api POST '/auth/verify-phone' @{ phone = $phone; code = '000000' }
    Assert-Status "Código incorrecto para $Name es rechazado" $wrongCode 400
    $code = Get-VerificationCode $phone
    Assert-Status "Verificación de teléfono de $Name" (Invoke-Api POST '/auth/verify-phone' @{ phone = $phone; code = $code }) 200
    return $phone
}

function Connect-Account {
    param([string]$Phone)
    $login = Invoke-Api POST '/auth/login' @{ phone = $Phone; password = $password }
    if ($login.Status -ne 200) { throw "No fue posible iniciar sesión con $Phone ($($login.Status))" }
    return $login.Body
}

function Wait-Api {
    for ($attempt = 0; $attempt -lt 90; $attempt++) {
        if ((Invoke-Api GET '/public/health').Status -eq 200) { return }
        Start-Sleep -Seconds 2
    }
    throw "La API no respondió en $ApiUrl"
}

function Invoke-Compose {
    # docker escribe su progreso en stderr; Windows PowerShell 5.1 lo trataría como error.
    $previous = $ErrorActionPreference
    $ErrorActionPreference = 'Continue'
    try { docker compose @args 2>&1 | Out-Null } finally { $ErrorActionPreference = $previous }
    if ($LASTEXITCODE -ne 0) { throw "docker compose $args terminó con código $LASTEXITCODE" }
}

Write-Host "`n== Preparación" -ForegroundColor Cyan
Wait-Api
$adminPhone = New-VerifiedAccount 'E2E Admin' '1'
$companyPhone = New-VerifiedAccount 'E2E Empresa' '2'
$workerPhone = New-VerifiedAccount 'E2E Trabajador' '3'
$otherPhone = New-VerifiedAccount 'E2E Tercero' '4'

$sql = "INSERT INTO account_roles (account_id, role) SELECT id, 'ADMIN' FROM user_accounts u WHERE u.phone = '$adminPhone' AND u.phone_verified AND u.status = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM account_roles r WHERE r.account_id = u.id AND r.role = 'ADMIN');"
$promotion = docker compose exec -T db psql -U $DbUser -d $DbName -c $sql 2>&1
Assert-True 'Promoción local a ADMIN (procedimiento de docs/api.md)' ("$promotion" -match 'INSERT 0 1') "$promotion"

$admin = Connect-Account $adminPhone
$company = Connect-Account $companyPhone
$worker = Connect-Account $workerPhone
$other = Connect-Account $otherPhone

Write-Host "`n== Autorización administrativa" -ForegroundColor Cyan
Assert-Status 'Anónimo no accede a /admin' (Invoke-Api GET '/admin/offers') 401
Assert-Status 'Usuario sin rol no accede a /admin' (Invoke-Api GET '/admin/offers' -Token $worker.accessToken) 403
$category = Invoke-Api POST '/admin/categories' @{ name = "E2E Categoria $runId" } $admin.accessToken
Assert-Status 'Administrador crea categoría' $category 201
$categoryId = $category.Body.id

Write-Host "`n== Publicación y revisión de ofertas" -ForegroundColor Cyan
$serviceBody = @{
    type = 'SERVICE'; categoryId = $categoryId; title = "Plomería E2E $runId"
    description = 'Reparaciones del hogar.'; responsibilities = 'Instalación y arreglo de tuberías.'
    municipality = 'Puerto Asis'
}
$service = Invoke-Api POST '/offers' $serviceBody $worker.accessToken
Assert-Status 'Cuenta común publica un servicio' $service 201
$serviceId = $service.Body.id
$unverifiedJob = Invoke-Api POST '/offers' ($serviceBody.Clone() | ForEach-Object { $_.type = 'JOB'; $_ }) $company.accessToken
Assert-Status 'Un servicio no admite correo empresarial' (Invoke-Api POST '/offers' ($serviceBody.Clone() | ForEach-Object { $_.contactEmail = 'a@b.co'; $_ }) $worker.accessToken) 400
Assert-Status 'Cuenta sin empresa verificada no publica empleos' $unverifiedJob 403
Assert-True 'El error indica verificar la empresa' ($unverifiedJob.Code -eq 'VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB' -and $null -eq $unverifiedJob.Envelope.data)

$verification = Invoke-Api POST '/me/company-verification' @{ companyName = "Comercial E2E $runId"; taxId = "900$runId"; checkDigit = '7' } $company.accessToken
Assert-Status 'Empresa solicita verificación' $verification 201
$pendingVerifications = Invoke-Api GET '/admin/company-verifications/pending' -Token $admin.accessToken
$verificationId = @($pendingVerifications.Body.content | Where-Object { $_.id -eq $verification.Body.id })[0].id
Assert-True 'Solicitud aparece en la cola administrativa' ($null -ne $verificationId)
Assert-True 'La cola muestra el nombre del solicitante' (-not [string]::IsNullOrWhiteSpace(@($pendingVerifications.Body.content | Where-Object { $_.id -eq $verificationId })[0].requesterName))
Assert-Status 'Administrador aprueba la empresa' (Invoke-Api PATCH "/admin/company-verifications/$verificationId" @{ approved = $true; reason = 'NIT consultado' } $admin.accessToken) 200
$companyRefreshed = Invoke-Api POST '/auth/refresh' @{ refreshToken = $company.refreshToken }
Assert-Status 'Empresa renueva su sesión con el nuevo rol' $companyRefreshed 200
$company = $companyRefreshed.Body

$offerBody = @{
    type = 'JOB'; categoryId = $categoryId; title = "Auxiliar de bodega E2E $runId"
    description = 'Apoyo en inventario y despacho.'; responsibilities = 'Recibir y organizar mercancia.'
    municipality = 'Puerto Asis'; salaryMin = 1300000; salaryMax = 1600000; address = 'Barrio Centro'
    contactEmail = "rrhh$runId@empresa.test"
}
$offer = Invoke-Api POST '/offers' $offerBody $company.accessToken
Assert-Status 'Empresa verificada publica un empleo' $offer 201
$offerId = $offer.Body.id
Assert-True 'Oferta nueva queda pendiente de revisión' ($offer.Body.status -eq 'PENDING_REVIEW') "estado: $($offer.Body.status)"
Assert-Status 'Oferta pendiente no es visible públicamente' (Invoke-Api GET "/offers/$offerId") 404
Assert-Status 'Usuario ajeno no puede editar la oferta' (Invoke-Api PATCH "/offers/$offerId" $offerBody $worker.accessToken) 404
Assert-Status 'Aprobar sin motivo es rechazado' (Invoke-Api PATCH "/admin/offers/$offerId/review" @{ approved = $true } $admin.accessToken) 400
Assert-Status 'Administrador aprueba la oferta' (Invoke-Api PATCH "/admin/offers/$offerId/review" @{ approved = $true; reason = 'Cumple las reglas' } $admin.accessToken) 200
$publicOffer = Invoke-Api GET "/offers/$offerId"
Assert-Status 'Oferta aprobada es visible públicamente' $publicOffer 200
Assert-True 'El detalle público incluye el correo empresarial' ($publicOffer.Body.contactEmail -eq "rrhh$runId@empresa.test") "obtenido: $($publicOffer.Body.contactEmail)"
Assert-True 'El detalle público trae el authorId de la oferta propia' ($null -ne $publicOffer.Body.authorId -and $publicOffer.Body.authorId -eq $offer.Body.authorId) "obtenido: $($publicOffer.Body.authorId)"
Assert-True 'Detalle público sin teléfono ni dirección' (-not ($publicOffer.Raw -match [regex]::Escape($companyPhone)) -and -not ($publicOffer.Raw -match 'Barrio Centro'))
$search = Invoke-Api GET "/offers?q=$runId"
Assert-True 'Búsqueda pública encuentra la oferta activa' ($search.Status -eq 200 -and @($search.Body.content | Where-Object { $_.id -eq $offerId }).Count -eq 1)
Assert-True 'La búsqueda devuelve el sobre con página anidada y code OK' ($search.Code -eq 'OK' -and $null -ne $search.Body.page.totalElements -and $null -eq $search.Body.pageable)

Write-Host "`n== Postulación y contacto protegido" -ForegroundColor Cyan
$application = Invoke-Api POST '/applications' @{ offerId = $offerId } $worker.accessToken
Assert-Status 'Trabajador se postula' $application 201
$applicationId = $application.Body.id
$duplicate = Invoke-Api POST '/applications' @{ offerId = $offerId } $worker.accessToken
Assert-Status 'Postulación duplicada es rechazada' $duplicate 409
Assert-True 'El error trae el sobre con el code estable' ($duplicate.Code -eq 'ALREADY_APPLIED' -and $null -eq $duplicate.Envelope.data -and $null -ne $duplicate.Envelope.msg)
$ownForOffer = Invoke-Api GET "/applications/mine?offerId=$offerId&size=1" -Token $worker.accessToken
Assert-Status 'El filtro offerId devuelve la postulación propia a la oferta' $ownForOffer 200
Assert-True 'El filtro trae esa única postulación' ($ownForOffer.Body.page.totalElements -eq 1 -and @($ownForOffer.Body.content)[0].id -eq $applicationId -and @($ownForOffer.Body.content)[0].offerId -eq $offerId)
$noneForOffer = Invoke-Api GET "/applications/mine?offerId=$offerId&size=1" -Token $other.accessToken
Assert-Status 'El filtro sin postulación responde una página vacía' $noneForOffer 200
Assert-True 'La página vacía trae content vacío y totalElements 0' (@($noneForOffer.Body.content).Count -eq 0 -and $noneForOffer.Body.page.totalElements -eq 0)
Assert-Status 'Un offerId no numérico es rechazado' (Invoke-Api GET '/applications/mine?offerId=abc' -Token $worker.accessToken) 400
Assert-Status 'Un offerId menor que 1 es rechazado' (Invoke-Api GET '/applications/mine?offerId=0' -Token $worker.accessToken) 400
Assert-Status 'El filtro sin sesión es rechazado' (Invoke-Api GET "/applications/mine?offerId=$offerId") 401
$received = Invoke-Api GET "/offers/$offerId/applications" -Token $company.accessToken
Assert-Status 'Empresa titular ve sus postulaciones' $received 200
Assert-True 'Listado de postulaciones sin teléfono y con contacto habilitado para la empresa verificada' (-not ($received.Raw -match [regex]::Escape($workerPhone)) -and @($received.Body.content)[0].contactAvailable)
$workerId = (Invoke-Api GET '/me' -Token $worker.accessToken).Body.id
Assert-True 'La postulación de la empresa trae el applicantId del trabajador' (@($received.Body.content | Where-Object { $_.applicantId -eq $workerId }).Count -ge 1) "esperado: $workerId"
Assert-Status 'Cuenta sin empresa verificada no obtiene el teléfono' (Invoke-Api GET "/applications/$applicationId/contact" -Token $other.accessToken) 403
Assert-Status 'Tercero no ve postulaciones de la oferta ajena' (Invoke-Api GET "/offers/$offerId/applications" -Token $other.accessToken) 403, 404

$contact = Invoke-Api GET "/applications/$applicationId/contact" -Token $company.accessToken
Assert-Status 'Empresa verificada titular obtiene el teléfono' $contact 200
Assert-True 'El teléfono revelado es el del postulante' ($contact.Body.phone -eq $workerPhone) "obtenido: $($contact.Body.phone)"
Assert-True 'El contacto incluye el enlace de WhatsApp del postulante' ($contact.Body.whatsappUrl -like ('https://wa.me/' + $workerPhone.TrimStart('+') + '?text=*')) "obtenido: $($contact.Body.whatsappUrl)"
Assert-Status 'Tercero no obtiene el teléfono del postulante' (Invoke-Api GET "/applications/$applicationId/contact" -Token $other.accessToken) 403, 404

Write-Host "`n== Contacto de ofertas de servicio" -ForegroundColor Cyan
Assert-Status 'Administrador aprueba el servicio' (Invoke-Api PATCH "/admin/offers/$serviceId/review" @{ approved = $true; reason = 'Cumple las reglas' } $admin.accessToken) 200
$publicService = Invoke-Api GET "/offers/$serviceId"
Assert-Status 'El servicio aprobado es visible públicamente' $publicService 200
Assert-True 'El detalle público del servicio no trae teléfono ni enlace' (-not ($publicService.Raw -match [regex]::Escape($workerPhone)) -and -not ($publicService.Raw -match 'whatsappUrl'))
$serviceContactPath = "/offers/$serviceId/contact"
$unauthenticatedContact = Invoke-Api GET $serviceContactPath
Assert-Status 'El visitante no obtiene el contacto del servicio' $unauthenticatedContact 401
Assert-True 'El error del visitante trae el code UNAUTHENTICATED' ($unauthenticatedContact.Code -eq 'UNAUTHENTICATED' -and $null -eq $unauthenticatedContact.Envelope.data)
$serviceContact = Invoke-Api GET $serviceContactPath -Token $other.accessToken
Assert-Status 'Cuenta verificada obtiene el contacto del servicio' $serviceContact 200
Assert-True 'El contacto del servicio es el teléfono del autor' ($serviceContact.Body.phone -eq $workerPhone) "obtenido: $($serviceContact.Body.phone)"
Assert-True 'El contacto del servicio incluye el enlace de WhatsApp del autor' ($serviceContact.Body.whatsappUrl -like ('https://wa.me/' + $workerPhone.TrimStart('+') + '?text=*')) "obtenido: $($serviceContact.Body.whatsappUrl)"
$ownContact = Invoke-Api GET $serviceContactPath -Token $worker.accessToken
Assert-Status 'El autor no consulta el contacto de su propio servicio' $ownContact 409
Assert-True 'El rechazo del autor trae el code CANNOT_CONTACT_OWN_OFFER' ($ownContact.Code -eq 'CANNOT_CONTACT_OWN_OFFER')
$jobContact = Invoke-Api GET "/offers/$offerId/contact" -Token $other.accessToken
Assert-Status 'Un empleo no ofrece contacto directo' $jobContact 409
Assert-True 'El rechazo del empleo trae el code OFFER_CONTACT_NOT_AVAILABLE' ($jobContact.Code -eq 'OFFER_CONTACT_NOT_AVAILABLE')

Write-Host "`n== Moderación de ofertas publicadas" -ForegroundColor Cyan
$pendingQueue = Invoke-Api GET '/admin/offers?size=100' -Token $admin.accessToken
Assert-Status 'Sin estado el listado administrativo es la cola de pendientes' $pendingQueue 200
Assert-True 'La cola solo contiene ofertas pendientes' (@($pendingQueue.Body.content | Where-Object { $_.status -ne 'PENDING_REVIEW' }).Count -eq 0)
$activeQueue = Invoke-Api GET '/admin/offers?status=ACTIVE&size=100' -Token $admin.accessToken
Assert-Status 'El administrador lista las ofertas activas' $activeQueue 200
Assert-True 'El listado de activas incluye el servicio aprobado' (@($activeQueue.Body.content | Where-Object { $_.id -eq $serviceId -and $_.status -eq 'ACTIVE' }).Count -eq 1)
Assert-Status 'Un estado desconocido en el listado es rechazado' (Invoke-Api GET '/admin/offers?status=ZZZ' -Token $admin.accessToken) 400
Assert-Status 'Ocultar sin motivo es rechazado' (Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=HIDE" @{} $admin.accessToken) 400
$hiddenService = Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=HIDE" @{ reason = 'Contenido dudoso' } $admin.accessToken
Assert-Status 'El administrador oculta una oferta activa' $hiddenService 200
Assert-True 'La oferta ocultada queda en estado HIDDEN' ($hiddenService.Body.status -eq 'HIDDEN') "estado: $($hiddenService.Body.status)"
Assert-Status 'La oferta oculta deja de ser pública' (Invoke-Api GET "/offers/$serviceId") 404
$hiddenQueue = Invoke-Api GET '/admin/offers?status=HIDDEN&size=100' -Token $admin.accessToken
Assert-True 'La oferta oculta aparece en el listado de ocultas' (@($hiddenQueue.Body.content | Where-Object { $_.id -eq $serviceId }).Count -eq 1)
$restoredService = Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=RESTORE" @{ reason = 'Revisada, es válida' } $admin.accessToken
Assert-Status 'El administrador restaura la oferta oculta' $restoredService 200
Assert-Status 'La oferta restaurada vuelve a ser pública' (Invoke-Api GET "/offers/$serviceId") 200
$serviceReport = Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $serviceId; category = 'SUSPICIOUS_OFFER' } $other.accessToken
Assert-Status 'Reporte de la oferta de servicio' $serviceReport 201
$hideByReport = Invoke-Api PATCH "/admin/reports/$($serviceReport.Body.id)/resolution" @{ decision = 'RESOLVE'; reason = 'Información falsa confirmada'; action = 'HIDE' } $admin.accessToken
Assert-Status 'Resolver el reporte con HIDE' $hideByReport 200
Assert-True 'El reporte queda RESOLVED y la oferta HIDDEN en la misma respuesta' ($hideByReport.Body.status -eq 'RESOLVED' -and $hideByReport.Body.target.offerStatus -eq 'HIDDEN')
Assert-Status 'La oferta ocultada por el reporte deja de ser pública' (Invoke-Api GET "/offers/$serviceId") 404
Assert-Status 'El administrador restaura la oferta ocultada por el reporte' (Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=RESTORE" @{ reason = 'Era válida' } $admin.accessToken) 200
Assert-Status 'La oferta restaurada vuelve a ser pública otra vez' (Invoke-Api GET "/offers/$serviceId") 200
$restoreActive = Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=RESTORE" @{ reason = 'Otra vez' } $admin.accessToken
Assert-Status 'Restaurar una oferta activa es rechazado' $restoreActive 409
Assert-True 'El rechazo trae el code OFFER_STATE_INVALID' ($restoreActive.Code -eq 'OFFER_STATE_INVALID' -and $null -eq $restoreActive.Envelope.data)
Assert-Status 'El administrador cierra la oferta con motivo' (Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=CLOSE" @{ reason = 'Vacante cubierta' } $admin.accessToken) 200
Assert-Status 'Ocultar una oferta cerrada es rechazado' (Invoke-Api PATCH "/admin/offers/$serviceId/moderation?action=HIDE" @{ reason = 'Tarde' } $admin.accessToken) 409

Write-Host "`n== Reportes, suspensión y apelación" -ForegroundColor Cyan
$report = Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $offerId; category = 'SPAM'; explanation = 'Prueba E2E' } $other.accessToken
Assert-Status 'Usuario reporta una oferta' $report 201
Assert-Status 'Reporte duplicado es rechazado' (Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $offerId; category = 'SPAM' } $other.accessToken) 409
$wrongCategory = Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $offerId; category = 'IMPERSONATION' } $other.accessToken
Assert-Status 'Una categoría de usuarios en una oferta es rechazada' $wrongCategory 400
Assert-True 'El rechazo trae el code REPORT_CATEGORY_NOT_ALLOWED' ($wrongCategory.Code -eq 'REPORT_CATEGORY_NOT_ALLOWED' -and $null -eq $wrongCategory.Envelope.data)
$otherWithoutExplanation = Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $offerId; category = 'OTHER' } $other.accessToken
Assert-Status 'Otro sin explicación es rechazado' $otherWithoutExplanation 400
Assert-True 'El rechazo trae el code REPORT_EXPLANATION_REQUIRED' ($otherWithoutExplanation.Code -eq 'REPORT_EXPLANATION_REQUIRED')
$reportList = Invoke-Api GET '/admin/reports?size=100' -Token $admin.accessToken
$reportRow = @($reportList.Body.content | Where-Object { $_.id -eq $report.Body.id })[0]
Assert-True 'El reporte trae el resumen de su objetivo sin teléfono' ($null -ne $reportRow.target -and $reportRow.target.title -and $reportRow.target.offerStatus -eq 'ACTIVE' -and $null -eq $reportRow.target.phone)
$reportContact = Invoke-Api GET "/admin/reports/$($report.Body.id)/contact" -Token $admin.accessToken
Assert-Status 'El moderador abre el contacto del reporte' $reportContact 200
Assert-True 'El contacto trae el teléfono y el enlace de WhatsApp' ($reportContact.Body.phone -and $reportContact.Body.whatsappUrl -like 'https://wa.me/*')
$contactHistory = Invoke-Api GET '/admin/actions?size=100' -Token $admin.accessToken
Assert-True 'El historial registra quién abrió el contacto' (@($contactHistory.Body.content | Where-Object { $_.action -eq 'CONTACT_OPENED' -and $_.targetId -eq $reportContact.Body.accountId }).Count -ge 1)
Assert-Status 'Administrador descarta el reporte' (Invoke-Api PATCH "/admin/reports/$($report.Body.id)/resolution" @{ decision = 'DISMISS'; reason = 'Sin evidencia' } $admin.accessToken) 200

$otherAccountId = (Invoke-Api GET '/me' -Token $other.accessToken).Body.id
Assert-Status 'Administrador suspende una cuenta' (Invoke-Api PATCH "/admin/accounts/$otherAccountId/suspension" @{ reason = 'Prueba E2E' } $admin.accessToken) 200
Assert-Status 'Cuenta suspendida no puede iniciar sesión' (Invoke-Api POST '/auth/login' @{ phone = $otherPhone; password = $password }) 401
Assert-Status 'Cuenta suspendida no puede renovar sesión' (Invoke-Api POST '/auth/refresh' @{ refreshToken = $other.refreshToken }) 401
Assert-Status 'Cuenta suspendida no accede a rutas protegidas' (Invoke-Api GET '/me' -Token $other.accessToken) 401
$appeal = Invoke-Api POST '/appeals' @{ targetType = 'USER'; targetId = $otherAccountId; explanation = 'Solicito revision' } $other.accessToken
Assert-Status 'Cuenta suspendida puede apelar' $appeal 201
Assert-Status 'Administrador acepta la apelación' (Invoke-Api PATCH "/admin/appeals/$($appeal.Body.id)/resolution" @{ decision = 'ACCEPT'; reason = 'Evidencia valida' } $admin.accessToken) 200
$other = Connect-Account $otherPhone
$notices = Invoke-Api GET '/notifications/mine' -Token $other.accessToken
Assert-True 'Afectado recibe avisos de suspensión y apelación con motivo' ($notices.Status -eq 200 -and @($notices.Body.content | Where-Object { $_.reason }).Count -ge 2)
$unreadBefore = Invoke-Api GET '/notifications/mine/unread-count' -Token $other.accessToken
Assert-True 'El conteo de avisos sin leer coincide con los avisos nuevos' ($unreadBefore.Status -eq 200 -and $unreadBefore.Body.count -ge 2 -and $unreadBefore.Body.count -eq @($notices.Body.content | Where-Object { -not $_.readAt }).Count)
$firstNotice = $notices.Body.content[0]
$foreignRead = Invoke-Api PATCH "/notifications/$($firstNotice.id)/read" -Token $admin.accessToken
Assert-Status 'Marcar el aviso de otra persona es 404' $foreignRead 404
Assert-True 'El rechazo trae el code NOTICE_NOT_FOUND' ($foreignRead.Code -eq 'NOTICE_NOT_FOUND' -and $null -eq $foreignRead.Envelope.data)
$readOne = Invoke-Api PATCH "/notifications/$($firstNotice.id)/read" -Token $other.accessToken
Assert-Status 'Marcar un aviso propio como leído' $readOne 200
Assert-True 'El aviso vuelve con su fecha de lectura' ($readOne.Body.id -eq $firstNotice.id -and $readOne.Body.readAt)
$readAgain = Invoke-Api PATCH "/notifications/$($firstNotice.id)/read" -Token $other.accessToken
Assert-True 'Marcarlo otra vez conserva la fecha de lectura' ($readAgain.Status -eq 200 -and $readAgain.Body.readAt -eq $readOne.Body.readAt)
$unreadAfterOne = Invoke-Api GET '/notifications/mine/unread-count' -Token $other.accessToken
Assert-True 'El conteo baja en uno' ($unreadAfterOne.Body.count -eq ($unreadBefore.Body.count - 1))
$readAll = Invoke-Api PATCH '/notifications/mine/read' -Token $other.accessToken
Assert-Status 'Marcar todos los avisos como leídos' $readAll 200
Assert-True 'Marcar todos responde con data nula' ($null -eq $readAll.Envelope.data)
$unreadAfterAll = Invoke-Api GET '/notifications/mine/unread-count' -Token $other.accessToken
Assert-True 'El conteo queda en cero' ($unreadAfterAll.Status -eq 200 -and $unreadAfterAll.Body.count -eq 0)
Assert-Status 'El conteo sin sesión es 401' (Invoke-Api GET '/notifications/mine/unread-count') 401
$history = Invoke-Api GET '/admin/actions?size=100' -Token $admin.accessToken
Assert-True 'Historial de moderación registra las acciones' ($history.Status -eq 200 -and @($history.Body.content | Where-Object { $_.targetId -eq $otherAccountId }).Count -ge 2)

Write-Host "`n== Resolver un reporte con acción" -ForegroundColor Cyan
$reportedPhone = New-VerifiedAccount 'E2E Reportada' '6'
$reported = Connect-Account $reportedPhone
$reportedId = (Invoke-Api GET '/me' -Token $reported.accessToken).Body.id
$userReport = Invoke-Api POST '/reports' @{ targetType = 'USER'; targetId = $reportedId; category = 'HARASSMENT' } $company.accessToken
Assert-Status 'Reporte de una cuenta' $userReport 201
$mismatch = Invoke-Api PATCH "/admin/reports/$($userReport.Body.id)/resolution" @{ decision = 'RESOLVE'; reason = 'Prueba'; action = 'HIDE' } $admin.accessToken
Assert-Status 'Una acción de oferta sobre un reporte de cuenta es rechazada' $mismatch 400
Assert-True 'El rechazo trae el code REPORT_ACTION_NOT_ALLOWED' ($mismatch.Code -eq 'REPORT_ACTION_NOT_ALLOWED' -and $null -eq $mismatch.Envelope.data)
$suspendByReport = Invoke-Api PATCH "/admin/reports/$($userReport.Body.id)/resolution" @{ decision = 'RESOLVE'; reason = 'Acoso confirmado'; action = 'SUSPEND' } $admin.accessToken
Assert-Status 'Resolver el reporte con SUSPEND' $suspendByReport 200
Assert-True 'El reporte queda RESOLVED y la cuenta SUSPENDED en la misma respuesta' ($suspendByReport.Body.status -eq 'RESOLVED' -and $suspendByReport.Body.target.accountStatus -eq 'SUSPENDED')
Assert-Status 'La cuenta suspendida por el reporte no puede iniciar sesión' (Invoke-Api POST '/auth/login' @{ phone = $reportedPhone; password = $password }) 401
$closedOfferReport = Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $serviceId; category = 'SPAM' } $company.accessToken
Assert-Status 'Reporte de una oferta de servicio ya cerrada' $closedOfferReport 201
$failedAction = Invoke-Api PATCH "/admin/reports/$($closedOfferReport.Body.id)/resolution" @{ decision = 'RESOLVE'; reason = 'Prueba'; action = 'HIDE' } $admin.accessToken
Assert-Status 'Ocultar una oferta cerrada al resolver es rechazado' $failedAction 409
Assert-True 'El rechazo trae el code OFFER_STATE_INVALID' ($failedAction.Code -eq 'OFFER_STATE_INVALID' -and $null -eq $failedAction.Envelope.data)
$stillOpen = Invoke-Api GET '/admin/reports?size=100' -Token $admin.accessToken
Assert-True 'El reporte sigue abierto cuando la acción falla' (@($stillOpen.Body.content | Where-Object { $_.id -eq $closedOfferReport.Body.id }).Count -eq 1)
Assert-Status 'Se descarta el reporte sin acción' (Invoke-Api PATCH "/admin/reports/$($closedOfferReport.Body.id)/resolution" @{ decision = 'DISMISS'; reason = 'La oferta ya estaba cerrada' } $admin.accessToken) 200

Write-Host "`n== Oferta enviada a revisión por reportes" -ForegroundColor Cyan
$reviewOffer = Invoke-Api POST '/offers' $offerBody $company.accessToken
Assert-Status 'La empresa publica una oferta que será reportada' $reviewOffer 201
$reviewOfferId = $reviewOffer.Body.id
Assert-Status 'El administrador aprueba la oferta que será reportada' (Invoke-Api PATCH "/admin/offers/$reviewOfferId/review" @{ approved = $true; reason = 'Cumple las reglas' } $admin.accessToken) 200
Assert-Status 'Primer reporte de la oferta' (Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $reviewOfferId; category = 'SPAM' } $other.accessToken) 201
Assert-Status 'Segundo reporte de la oferta' (Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $reviewOfferId; category = 'SCAM' } $worker.accessToken) 201
Assert-Status 'Con dos reportes la oferta sigue siendo pública' (Invoke-Api GET "/offers/$reviewOfferId") 200
Assert-Status 'Tercer reporte de la oferta' (Invoke-Api POST '/reports' @{ targetType = 'OFFER'; targetId = $reviewOfferId; category = 'FALSE_INFORMATION' } $admin.accessToken) 201
Assert-Status 'Con el tercer reporte la oferta deja de ser pública' (Invoke-Api GET "/offers/$reviewOfferId") 404
$ownReviewOffers = Invoke-Api GET '/offers/mine?size=100' -Token $company.accessToken
Assert-True 'La empresa ve su oferta en revisión y reportada' (@($ownReviewOffers.Body.content | Where-Object { $_.id -eq $reviewOfferId -and $_.status -eq 'PENDING_REVIEW' -and $_.reportedForReview }).Count -eq 1)
$pendingQueue = Invoke-Api GET '/admin/offers?status=PENDING_REVIEW&sort=createdAt,desc&size=100' -Token $admin.accessToken
Assert-True 'La cola de moderación marca la oferta como reportada' (@($pendingQueue.Body.content | Where-Object { $_.id -eq $reviewOfferId -and $_.reportedForReview }).Count -eq 1)
$reviewHistory = Invoke-Api GET '/admin/actions?size=100' -Token $admin.accessToken
Assert-True 'El historial registra el envío a revisión por el sistema' (@($reviewHistory.Body.content | Where-Object { $_.action -eq 'SENT_TO_REVIEW' -and $_.targetId -eq $reviewOfferId -and $_.actorId -eq 'SYSTEM' }).Count -eq 1)
$reviewReports = Invoke-Api GET '/admin/reports?size=100' -Token $admin.accessToken
$reportsOfOffer = @($reviewReports.Body.content | Where-Object { $_.targetType -eq 'OFFER' -and $_.targetId -eq $reviewOfferId })
Assert-True 'Los tres reportes de la oferta están abiertos' ($reportsOfOffer.Count -eq 3) "reportes: $($reportsOfOffer.Count)"
$hideFromReport = Invoke-Api PATCH "/admin/reports/$($reportsOfOffer[0].id)/resolution" @{ decision = 'RESOLVE'; reason = 'Información falsa confirmada'; action = 'HIDE' } $admin.accessToken
Assert-Status 'Resolver un reporte con HIDE oculta la oferta' $hideFromReport 200
$afterHide = Invoke-Api GET '/admin/reports?size=100' -Token $admin.accessToken
Assert-True 'La cascada resuelve los tres reportes de la oferta' (@($afterHide.Body.content | Where-Object { $_.targetType -eq 'OFFER' -and $_.targetId -eq $reviewOfferId }).Count -eq 0)
$ownAfterHide = Invoke-Api GET '/offers/mine?size=100' -Token $company.accessToken
Assert-True 'La oferta queda oculta y ya no está reportada' (@($ownAfterHide.Body.content | Where-Object { $_.id -eq $reviewOfferId -and $_.status -eq 'HIDDEN' -and -not $_.reportedForReview }).Count -eq 1)

Write-Host "`n== Cierre de oferta y de sesión" -ForegroundColor Cyan
# El trabajador ya se postuló a la oferta (SUBMITTED); otra persona se postula y la empresa la acepta antes del cierre.
$acceptedApplicantPhone = New-VerifiedAccount 'E2E Aceptado' '5'
$acceptedApplicant = Connect-Account $acceptedApplicantPhone
$acceptedApplication = Invoke-Api POST '/applications' @{ offerId = $offerId } $acceptedApplicant.accessToken
Assert-Status 'Otra persona se postula a la oferta' $acceptedApplication 201
Assert-Status 'La empresa acepta esa postulación' (Invoke-Api PATCH "/applications/$($acceptedApplication.Body.id)/status" @{ status = 'ACCEPTED' } $company.accessToken) 200
$acceptedDuplicate = Invoke-Api POST '/applications' @{ offerId = $offerId } $acceptedApplicant.accessToken
Assert-Status 'Volver a postularse con una postulación aceptada es rechazado' $acceptedDuplicate 409
Assert-True 'El rechazo trae el code ALREADY_APPLIED' ($acceptedDuplicate.Code -eq 'ALREADY_APPLIED' -and $null -eq $acceptedDuplicate.Envelope.data)
$ownApplication = Invoke-Api POST '/applications' @{ offerId = $offerId } $company.accessToken
Assert-Status 'La autora no se postula a su propia oferta' $ownApplication 409
Assert-True 'El rechazo trae el code CANNOT_APPLY_TO_OWN_OFFER y no el de empresa' ($ownApplication.Code -eq 'CANNOT_APPLY_TO_OWN_OFFER')
Assert-Status 'Titular cierra la oferta' (Invoke-Api POST "/offers/$offerId/close" -Token $company.accessToken) 200
Assert-Status 'Cerrar de nuevo la oferta cerrada es rechazado' (Invoke-Api POST "/offers/$offerId/close" -Token $company.accessToken) 409
$workerApplications = Invoke-Api GET '/applications/mine' -Token $worker.accessToken
Assert-True 'La postulación abierta pasa a CLOSED al cerrar la oferta' (@($workerApplications.Body.content | Where-Object { $_.id -eq $applicationId -and $_.status -eq 'CLOSED' }).Count -eq 1) "estados: $(@($workerApplications.Body.content | ForEach-Object { $_.status }) -join ', ')"
$acceptedApplications = Invoke-Api GET '/applications/mine' -Token $acceptedApplicant.accessToken
Assert-True 'La postulación aceptada conserva su estado' (@($acceptedApplications.Body.content | Where-Object { $_.id -eq $acceptedApplication.Body.id -and $_.status -eq 'ACCEPTED' }).Count -eq 1)
$closedByHand = Invoke-Api PATCH "/applications/$applicationId/status" @{ status = 'ACCEPTED' } $company.accessToken
Assert-Status 'La empresa no puede cambiar una postulación CLOSED' $closedByHand 409
Assert-True 'El rechazo trae el code APPLICATION_STATUS_INVALID' ($closedByHand.Code -eq 'APPLICATION_STATUS_INVALID' -and $null -eq $closedByHand.Envelope.data)
Assert-Status 'Oferta cerrada deja de ser pública' (Invoke-Api GET "/offers/$offerId") 404
Assert-Status 'Cierre de sesión' (Invoke-Api POST '/auth/logout' @{ refreshToken = $worker.refreshToken }) 200
Assert-Status 'Refresh token revocado ya no sirve' (Invoke-Api POST '/auth/refresh' @{ refreshToken = $worker.refreshToken }) 401

Write-Host "`n== Revocación de la verificación de una empresa" -ForegroundColor Cyan
# Empresa aparte: la revocación le quita el rol y no debe afectar a la empresa de los demás flujos.
$revokedPhone = New-VerifiedAccount 'E2E Empresa Revocada' '7'
$revokedCompany = Connect-Account $revokedPhone
$revokedRequest = Invoke-Api POST '/me/company-verification' @{ companyName = "Revocada E2E $runId"; taxId = "901$runId"; checkDigit = '3' } $revokedCompany.accessToken
Assert-Status 'La empresa a revocar solicita la verificación' $revokedRequest 201
$revokedVerificationId = $revokedRequest.Body.id
Assert-Status 'Moderación aprueba la empresa a revocar' (Invoke-Api PATCH "/admin/company-verifications/$revokedVerificationId" @{ approved = $true; reason = 'NIT consultado' } $admin.accessToken) 200
$revokedCompany = (Invoke-Api POST '/auth/refresh' @{ refreshToken = $revokedCompany.refreshToken }).Body
$revokedOffer = Invoke-Api POST '/offers' $offerBody $revokedCompany.accessToken
Assert-Status 'La empresa verificada publica un empleo' $revokedOffer 201
$revokedOfferId = $revokedOffer.Body.id
Assert-Status 'Moderación aprueba el empleo' (Invoke-Api PATCH "/admin/offers/$revokedOfferId/review" @{ approved = $true; reason = 'Cumple las reglas' } $admin.accessToken) 200
Assert-Status 'El empleo activo es público' (Invoke-Api GET "/offers/$revokedOfferId") 200
$employerApplies = Invoke-Api POST '/applications' @{ offerId = $revokedOfferId } $company.accessToken
Assert-Status 'Una empresa verificada no se postula a la oferta de otra empresa' $employerApplies 403
Assert-True 'El rechazo trae el code EMPLOYER_CANNOT_APPLY y data nula' ($employerApplies.Code -eq 'EMPLOYER_CANNOT_APPLY' -and $null -eq $employerApplies.Envelope.data)
Assert-True 'Esa empresa no queda con una postulación creada' ((Invoke-Api GET "/applications/mine?offerId=$revokedOfferId" -Token $company.accessToken).Body.page.totalElements -eq 0)

$verifiedList = Invoke-Api GET '/admin/company-verifications?status=VERIFIED&size=100' -Token $admin.accessToken
Assert-Status 'Moderación lista las verificaciones vigentes' $verifiedList 200
Assert-True 'La empresa aparece entre las verificadas' (@($verifiedList.Body.content | Where-Object { $_.id -eq $revokedVerificationId }).Count -eq 1)
Assert-Status 'Un estado desconocido en el listado de verificaciones es rechazado' (Invoke-Api GET '/admin/company-verifications?status=ZZZ' -Token $admin.accessToken) 400
Assert-Status 'Revocar sin motivo es rechazado' (Invoke-Api PATCH "/admin/company-verifications/$revokedVerificationId/revocation" @{} $admin.accessToken) 400
Assert-Status 'Una cuenta sin rol administrativo no revoca' (Invoke-Api PATCH "/admin/company-verifications/$revokedVerificationId/revocation" @{ reason = 'Prueba' } $worker.accessToken) 401, 403

$revocation = Invoke-Api PATCH "/admin/company-verifications/$revokedVerificationId/revocation" @{ reason = 'El NIT resultó falso' } $admin.accessToken
Assert-Status 'Moderación revoca la verificación' $revocation 200
Assert-True 'La verificación queda REVOKED con su motivo' ($revocation.Body.status -eq 'REVOKED' -and $revocation.Body.reviewReason -eq 'El NIT resultó falso') "estado: $($revocation.Body.status)"
$secondRevocation = Invoke-Api PATCH "/admin/company-verifications/$revokedVerificationId/revocation" @{ reason = 'Otra vez' } $admin.accessToken
Assert-Status 'Revocar una verificación ya revocada es rechazado' $secondRevocation 409
Assert-True 'El rechazo trae el code VERIFICATION_NOT_REVOCABLE' ($secondRevocation.Code -eq 'VERIFICATION_NOT_REVOCABLE' -and $null -eq $secondRevocation.Envelope.data)

Assert-Status 'La oferta de la empresa revocada deja de ser pública' (Invoke-Api GET "/offers/$revokedOfferId") 404
$revokedOwnOffers = Invoke-Api GET '/offers/mine?size=100' -Token $revokedCompany.accessToken
Assert-True 'La empresa ve su oferta INACTIVE con el motivo' (@($revokedOwnOffers.Body.content | Where-Object { $_.id -eq $revokedOfferId -and $_.status -eq 'INACTIVE' -and $_.reviewReason -eq 'El NIT resultó falso' }).Count -eq 1)
$revokedMe = Invoke-Api GET '/me' -Token $revokedCompany.accessToken
Assert-True 'La cuenta pierde el rol EMPLOYER' (@($revokedMe.Body.roles) -notcontains 'EMPLOYER') "roles: $(@($revokedMe.Body.roles) -join ', ')"
$blockedJob = Invoke-Api POST '/offers' $offerBody $revokedCompany.accessToken
Assert-Status 'La empresa revocada no publica empleos' $blockedJob 403
Assert-True 'El rechazo trae el code VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB' ($blockedJob.Code -eq 'VERIFIED_COMPANY_REQUIRED_TO_PUBLISH_JOB')
Assert-Status 'La empresa revocada no edita la oferta inactiva' (Invoke-Api PATCH "/offers/$revokedOfferId" $offerBody $revokedCompany.accessToken) 403

$revokedNotices = Invoke-Api GET '/notifications/mine' -Token $revokedCompany.accessToken
Assert-True 'La empresa recibe el aviso de revocación con motivo' (@($revokedNotices.Body.content | Where-Object { $_.targetType -eq 'USER' -and $_.action -eq 'COMPANY_VERIFICATION_REVOKED' -and $_.reason -eq 'El NIT resultó falso' }).Count -eq 1)
$revocationHistory = Invoke-Api GET '/admin/actions?size=100' -Token $admin.accessToken
Assert-True 'El historial registra la revocación' (@($revocationHistory.Body.content | Where-Object { $_.action -eq 'COMPANY_VERIFICATION_REVOKED' }).Count -ge 1)
Assert-True 'El historial registra la inactivación de la oferta' (@($revocationHistory.Body.content | Where-Object { $_.action -eq 'INACTIVATED' -and $_.targetId -eq $revokedOfferId }).Count -eq 1)

$resubmission = Invoke-Api POST '/me/company-verification' @{ companyName = "Revocada E2E $runId"; taxId = "901$runId"; checkDigit = '3' } $revokedCompany.accessToken
Assert-Status 'La empresa vuelve a solicitar la verificación' $resubmission 201
Assert-Status 'Moderación aprueba de nuevo la empresa' (Invoke-Api PATCH "/admin/company-verifications/$revokedVerificationId" @{ approved = $true; reason = 'Documentos corregidos' } $admin.accessToken) 200
$revokedCompany = (Invoke-Api POST '/auth/refresh' @{ refreshToken = $revokedCompany.refreshToken }).Body
$recovered = Invoke-Api PATCH "/offers/$revokedOfferId" $offerBody $revokedCompany.accessToken
Assert-Status 'La empresa reverificada guarda la oferta inactiva' $recovered 200
Assert-True 'La oferta guardada vuelve a revisión' ($recovered.Body.status -eq 'PENDING_REVIEW') "estado: $($recovered.Body.status)"

Write-Host "`n== Advertencias a cuentas" -ForegroundColor Cyan
$moderatorPhone = New-VerifiedAccount 'E2E Moderador' '8'
$moderatorSql = "INSERT INTO account_roles (account_id, role) SELECT id, 'MODERATOR' FROM user_accounts u WHERE u.phone = '$moderatorPhone' AND u.phone_verified AND u.status = 'ACTIVE' AND NOT EXISTS (SELECT 1 FROM account_roles r WHERE r.account_id = u.id AND r.role = 'MODERATOR');"
$moderatorPromotion = docker compose exec -T db psql -U $DbUser -d $DbName -c $moderatorSql 2>&1
Assert-True 'Promoción local a MODERATOR' ("$moderatorPromotion" -match 'INSERT 0 1') "$moderatorPromotion"
$moderator = Connect-Account $moderatorPhone
$warnedPhone = New-VerifiedAccount 'E2E Advertida' '9'
$warned = Connect-Account $warnedPhone
$warnedId = (Invoke-Api GET '/me' -Token $warned.accessToken).Body.id
$adminId = (Invoke-Api GET '/me' -Token $admin.accessToken).Body.id

$firstWarning = Invoke-Api POST "/admin/accounts/$warnedId/warnings" @{ reason = 'Lenguaje ofensivo en una oferta' } $moderator.accessToken
Assert-Status 'Un moderador advierte a una cuenta' $firstWarning 201
Assert-True 'La advertencia responde la acción registrada' ($firstWarning.Code -eq 'OK' -and $firstWarning.Body.action -eq 'WARN' -and $firstWarning.Body.targetType -eq 'USER' -and $firstWarning.Body.targetId -eq $warnedId -and $firstWarning.Body.reason -eq 'Lenguaje ofensivo en una oferta' -and $null -ne $firstWarning.Body.id -and $null -ne $firstWarning.Body.createdAt)
Assert-Status 'La cuenta advertida sigue pudiendo iniciar sesión' (Invoke-Api POST '/auth/login' @{ phone = $warnedPhone; password = $password }) 200
Assert-Status 'La sesión de la cuenta advertida sigue vigente' (Invoke-Api GET '/me' -Token $warned.accessToken) 200

$accountsList = Invoke-Api GET '/admin/accounts?sort=id,desc&size=100' -Token $moderator.accessToken
Assert-Status 'Moderación lista las cuentas' $accountsList 200
Assert-True 'El listado informa una advertencia en la cuenta advertida' (@($accountsList.Body.content | Where-Object { $_.id -eq $warnedId -and $_.warningCount -eq 1 }).Count -eq 1)
Assert-True 'Una cuenta nunca advertida informa cero advertencias' (@($accountsList.Body.content | Where-Object { $_.id -eq $adminId -and $_.warningCount -eq 0 }).Count -eq 1)
$warningHistory = Invoke-Api GET '/admin/actions?size=100' -Token $admin.accessToken
Assert-True 'El historial registra la advertencia con el moderador como actor' (@($warningHistory.Body.content | Where-Object { $_.action -eq 'WARN' -and $_.targetId -eq $warnedId -and $_.reason -eq 'Lenguaje ofensivo en una oferta' }).Count -eq 1)
$warnedNotices = Invoke-Api GET '/notifications/mine?size=100' -Token $warned.accessToken
Assert-True 'La persona recibe el aviso de advertencia con el motivo, sin leer' (@($warnedNotices.Body.content | Where-Object { $_.targetType -eq 'USER' -and $_.action -eq 'WARN' -and $_.reason -eq 'Lenguaje ofensivo en una oferta' -and $null -eq $_.readAt }).Count -eq 1)

Assert-Status 'Una segunda advertencia a la misma cuenta' (Invoke-Api POST "/admin/accounts/$warnedId/warnings" @{ reason = 'Reincidencia' } $moderator.accessToken) 201
$accountsAfter = Invoke-Api GET '/admin/accounts?sort=id,desc&size=100' -Token $moderator.accessToken
Assert-True 'El conteo sube a dos advertencias' (@($accountsAfter.Body.content | Where-Object { $_.id -eq $warnedId -and $_.warningCount -eq 2 }).Count -eq 1)

$blankWarning = Invoke-Api POST "/admin/accounts/$warnedId/warnings" @{ reason = '   ' } $moderator.accessToken
Assert-Status 'Advertir con el motivo en blanco es rechazado' $blankWarning 400
Assert-True 'El rechazo trae VALIDATION_FAILED con el campo reason' ($blankWarning.Code -eq 'VALIDATION_FAILED' -and @($blankWarning.Envelope.details | Where-Object { $_.field -eq 'reason' }).Count -ge 1)
Assert-Status 'Advertir a una cuenta inexistente da 404' (Invoke-Api POST '/admin/accounts/999999999/warnings' @{ reason = 'Motivo' } $moderator.accessToken) 404
Assert-Status 'Una persona sin rol administrativo no advierte' (Invoke-Api POST "/admin/accounts/$warnedId/warnings" @{ reason = 'Motivo' } $acceptedApplicant.accessToken) 403
Assert-Status 'Sin sesión no se advierte' (Invoke-Api POST "/admin/accounts/$warnedId/warnings" @{ reason = 'Motivo' }) 401
$moderatorOnAdmin = Invoke-Api POST "/admin/accounts/$adminId/warnings" @{ reason = 'Motivo' } $moderator.accessToken
Assert-Status 'Un moderador no advierte a un administrador' $moderatorOnAdmin 403
Assert-True 'El rechazo trae el code ADMIN_WARNING_FORBIDDEN y data nula' ($moderatorOnAdmin.Code -eq 'ADMIN_WARNING_FORBIDDEN' -and $null -eq $moderatorOnAdmin.Envelope.data)
Assert-Status 'Un administrador advierte a otro administrador' (Invoke-Api POST "/admin/accounts/$adminId/warnings" @{ reason = 'Uso indebido de la cuenta' } $admin.accessToken) 201

$suspendedWarned = Invoke-Api PATCH "/admin/accounts/$warnedId/suspension" @{ suspendedUntil = $null; reason = 'Reportes acumulados' } $admin.accessToken
Assert-Status 'Suspender una cuenta advertida' $suspendedWarned 200
Assert-True 'La suspensión informa las dos advertencias' ($suspendedWarned.Body.warningCount -eq 2)
$restoredWarned = Invoke-Api PATCH "/admin/accounts/$warnedId/restore" @{ reason = 'Apelación aceptada' } $admin.accessToken
Assert-Status 'Restaurar una cuenta advertida' $restoredWarned 200
Assert-True 'La restauración informa las dos advertencias' ($restoredWarned.Body.warningCount -eq 2)

if ($VerifyPersistence) {
    Write-Host "`n== Persistencia tras reiniciar el stack" -ForegroundColor Cyan
    Invoke-Compose down
    Invoke-Compose up -d
    Wait-Api
    $companyAfter = Invoke-Api POST '/auth/login' @{ phone = $companyPhone; password = $password }
    Assert-Status 'La cuenta sigue existiendo tras reiniciar' $companyAfter 200
    $ownOffers = Invoke-Api GET '/offers/mine' -Token $companyAfter.Body.accessToken
    Assert-True 'La oferta y su estado se conservan tras reiniciar' (@($ownOffers.Body.content | Where-Object { $_.id -eq $offerId -and $_.status -eq 'CLOSED' }).Count -eq 1)
    Assert-Status 'Un access token emitido antes del reinicio sigue siendo válido' (Invoke-Api GET '/me' -Token $company.accessToken) 200
}

Write-Host "`nResultado: $script:passed correctas, $script:failed fallidas" -ForegroundColor $(if ($script:failed) { 'Red' } else { 'Green' })
if ($script:failed) { exit 1 }
