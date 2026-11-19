# Design

## Context

Ver `proposal.md` (Why) y `specs/user-auth/spec.md`. Estado actual observado:

- El backend ya expone `GET /api/admin/company-verifications/pending` (paginado, `submittedAt` ascendente con `id` de desempate) y `PATCH /api/admin/company-verifications/{id}`. `CompanyVerificationService.review` exige motivo solo al rechazar (`REJECTION_REASON_REQUIRED`, 400), responde `VERIFICATION_REQUEST_NOT_FOUND` (404) y `VERIFICATION_REQUEST_NOT_PENDING` (409), aprueba otorgando `EMPLOYER` y al rechazar lo revoca.
- `CompanyVerificationResponse` solo trae `accountId`; la cuenta (`UserAccount.fullName`) está en una relación `LAZY` de `CompanyVerification`.
- Las cuatro páginas administrativas (`offers`, `reports`, `users`, `categories`) son componentes standalone con TS, HTML y CSS externos, encabezado propio con enlaces y `app-logout-button`, señales `loading`/`message` y lectura con `AdminApiService` (`getAllPages`). `adminGuard` envía sin sesión a `/login` y sin rol administrativo a `/offers`; `/api/admin/**` exige `MODERATOR` o `ADMIN`.

## Goals / Non-Goals

**Goals:**
- Que un moderador decida sobre cada solicitud con los datos que necesita (empresa, NIT, solicitante, fecha) sin exponer contacto.
- Reutilizar el patrón de `admin-offers-page` y los endpoints existentes.

**Non-Goals:**
- Teléfono u otro contacto del solicitante, adjuntos (RUT, cámara de comercio) y validación automática del NIT.
- Revocar una verificación ya aprobada y negocios sin NIT (`clarify-publisher-eligibility`).
- Componente de navegación administrativa compartido.
- Nuevos endpoints, códigos de error o migraciones.

## Decisions

1. **`requesterName` en el DTO único.** Se agrega el campo a `CompanyVerificationResponse` y se llena con `verification.getAccount().getFullName()` en el mapeo del servicio. Lo ven las cuatro rutas que devuelven el recurso (el contrato exige un único DTO por recurso). *Alternativa descartada:* un DTO administrativo aparte, que violaría «un recurso, un DTO» y duplicaría el mapeo.
2. **Evitar N+1 en la cola.** `findAllByStatus` se anota con `@EntityGraph(attributePaths = "account")` para cargar la cuenta en la misma consulta paginada. Como es una relación a uno, no hay paginación en memoria. *Alternativa descartada:* cambiar la relación a `EAGER`, que afectaría a todas las consultas de verificación.
3. **Motivo por solicitud, no un campo compartido.** A diferencia de `admin-offers-page` (un único `textarea` para toda la lista), cada tarjeta tiene su propio campo opcional de motivo, guardado en un mapa de señal indexado por `id`. Con un campo compartido, el motivo de una solicitud podría enviarse por error en otra, y aquí el motivo es opcional al aprobar, así que no se puede forzar su llenado como en ofertas. Rechazar valida en la interfaz el motivo recortado no vacío; el servidor sigue siendo la autoridad (`REJECTION_REASON_REQUIRED`). El aviso va junto al campo de esa tarjeta (no en el mensaje general de arriba, que queda lejos en una lista larga): el campo se marca como inválido (`aria-invalid`, borde rojo), el aviso se anuncia con `role="alert"` y el campo recibe el foco; el aviso se quita al escribir.
4. **Un `409 VERIFICATION_REQUEST_NOT_PENDING` retira la tarjeta.** Otro revisor ya resolvió la solicitud: la interfaz lee el `code` en `ApiFailure`, avisa que ya no está pendiente y la quita de la lista, en lugar de dejarla reintentar. Un `404` se trata igual. Cualquier otro error conserva la lista y permite reintentar.
5. **Una decisión a la vez.** Una señal `reviewingId` deshabilita las acciones de la solicitud en curso y evita un segundo envío, como `reviewingOfferId` en ofertas.
6. **Servicio.** `AdminApiService` suma `pendingCompanyVerifications()` (con `getAllPages`) y `reviewCompanyVerification(id, approved, reason?)`. El tipo `CompanyVerificationResponse` sigue en `auth-api.service.ts` y gana `requesterName: string`; no se duplica. Si `reason` está vacío al aprobar, se omite del cuerpo.
7. **Navegación.** El enlace «Verificación de empresas» se agrega a mano en el encabezado de las cuatro páginas existentes y en la nueva. Extraer un componente compartido tocaría las mismas plantillas, pero es un refactor propio y queda fuera.
8. **Ruta.** `admin/company-verifications` en `admin.routes.ts`, con `adminGuard` y título «Verificación de empresas».
9. **Punto de entrada a la sección administrativa.** Una auditoría de rutas mostró que ninguna página fuera de `/admin/*` enlaza a ella. Se crea el componente standalone `app-admin-link` en `shared/ui/admin-link` (mismo patrón que `app-logout-button`): si hay sesión, pide `GET /api/me` con `AccountApiService.getProfile()` una vez por instancia y muestra «Moderación» (`/admin/offers`) solo si los roles incluyen `ADMIN` o `MODERATOR`; sin sesión, con otro rol o si la petición falla, no muestra nada. Se coloca en la cabecera de `/offers` y en la de `/account`. El servidor y `adminGuard` siguen siendo la autoridad: ocultar el enlace es solo comodidad. *Alternativas descartadas:* cambiar el destino del login de las cuentas administrativas a `/admin/offers` (altera el requisito «Destino por defecto de la interfaz» y el flujo de quien también publica o postula) y decodificar el token (el cliente no debe leer roles del token). Los roles administrativos se declaran en una constante compartida con `adminGuard`, para no duplicar la lista.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API (`api-contract`) | Sin endpoints nuevos. Los existentes ya devuelven `ApiResponse<T>`; la cola sigue paginada en base de datos con `PageRequests.resolve` (orden por defecto `submittedAt` + `id`; `sort` válidos `submittedAt` e `id`). Solo cambia la forma de `data` (campo nuevo), documentada en `docs/api.md`. |
| Errores con `code` estable | Se reutilizan `REJECTION_REASON_REQUIRED`, `VERIFICATION_REQUEST_NOT_FOUND`, `VERIFICATION_REQUEST_NOT_PENDING`, `UNAUTHENTICATED`, `ACCESS_DENIED` e `INVALID_PARAMETER`; no se crean códigos, así que el catálogo no cambia. |
| Un recurso, un DTO | `requesterName` va en el mismo DTO para las cuatro rutas. |
| Frontend: lectura del sobre | Solo en `ApiHttpService` y el interceptor; la página usa `AdminApiService` y lee `ApiFailure.code`. |
| `docs/frontend_conventions.md` y patrón existente | Componente standalone en `features/admin/pages/company-verifications` con TS, HTML y CSS externos, igual que `admin-offers-page`. |
| Prueba por archivo de lógica | Pruebas de servicio y de contrato en backend; specs de `AdminApiService` y del componente en frontend. |
| Privacidad de contacto | El DTO no incluye teléfono; una prueba lo verifica. |

## Risks / Trade-offs

- [El DTO compartido expone `requesterName` también al propio solicitante] → Es su propio nombre; sin riesgo de privacidad.
- [Un cliente que ya lea este DTO verá un campo nuevo] → Cambio aditivo; el único consumidor es este frontend y se alinea en el mismo change.
- [Los fixtures de frontend con `CompanyVerificationResponse` dejan de compilar al hacer el campo obligatorio] → Se actualizan en la misma tarea que el modelo.
- [Aprobar sin motivo reduce el rastro escrito] → La trazabilidad queda en `reviewedBy` y `reviewedAt`; acordado en la exploración.
- [El enlace «Moderación» hace una petición `GET /me` adicional en `/offers` y `/account`] → Solo cuando hay sesión; en `/account` es una segunda lectura barata. Se puede unificar con un caché de perfil en otro change si molesta.
- [Un moderador que pierde el rol sigue viendo el enlace hasta recargar] → `adminGuard` lo detiene al entrar; el efecto es solo visual.
- [Al rechazar, el servidor revoca `EMPLOYER`] → Comportamiento existente que no cambia; `clarify-publisher-eligibility` decidirá su efecto sobre ofertas.
