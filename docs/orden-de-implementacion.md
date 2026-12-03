# Orden de implementación de los changes

Guía del orden natural en que conviene implementar los changes de OpenSpec de BolsaTrabajo. Parte de las dependencias que declaran los `proposal.md`, del código existente y de las decisiones tomadas hasta ahora. Fecha del análisis: 2026-11-14. Última actualización del estado: 2026-11-20.

> **Qué está decidido y qué es sugerencia.** Las siguientes decisiones están confirmadas: el primer hito es un **piloto cerrado y funcional en Puerto Asís** (moderación manual); el proveedor de SMS real se pospone y el piloto usa el canal provisional por log; la recuperación de contraseña entra en el MVP porque es la vía del primer administrador; el MFA (TOTP) es solo para `ADMIN` y obligatorio antes de abrir al público; las sesiones de `ADMIN` y `MODERATOR` vencen a los 15 minutos de inactividad; y el **contrato de la API** (errores y respuestas uniformes) es **urgente** y obligatorio para endpoints existentes y nuevos: está declarado como regla en `openspec/config.yaml` y se resuelve en la Ola 0. El resto del orden es una propuesta basada en dependencias: puedes reordenar las olas, pero respeta las dependencias "duras" de la tabla de cada ola.

## Estado actual

| Change | Estado |
|---|---|
| `adopt-database-migrations`, `initial-project-setup` | ✅ Archivados |
| `add-placeholder-verification-sender` | ✅ Archivado |
| `bootstrap-platform-admin` | ✅ Implementado y archivado |
| `standardize-api-errors` (U1) | ✅ Implementado y archivado (2026-11-18); creó el spec `api-contract` |
| `standardize-api-responses` (U2) | ✅ Implementado y archivado (2026-11-18). Reemplazó el error plano de U1 por el sobre `ApiResponse<T>`. **La Ola 0 está completa** |
| `fix-profile-search-without-query` (U3) | ✅ Implementado y archivado (2026-11-18) |
| `add-profile-search-ui` (#27) | ✅ Implementado y archivado (2026-11-18). Se hizo sin #6 ni #7: la búsqueda no ofrece contacto (solo se expone al postularse), así que esa dependencia dejó de aplicar |
| `add-profile-search-filters` | ✅ Implementado y archivado (2026-11-18). Etiquetas en el perfil laboral y filtros por etiqueta en «Buscar trabajadores»; sincronizó `job-seeker-profiles` |
| `add-password-recovery-ui` (#1) | ✅ Implementado y archivado (2026-11-18); sincronizó `user-auth` |
| `add-logout-ui` (#2) | ✅ Implementado y archivado (2026-11-18); sincronizó `user-auth` |
| `harden-admin-sessions` (#3) | ✅ Implementado y archivado (2026-11-19); sincronizó `user-auth`. Sesión de `ADMIN` y `MODERATOR` con 15 min de inactividad, 8 h de tope y token de acceso de 5 min; roles de `/api/admin/**` leídos de la cuenta; migración `V3`. **La Ola 1 está completa.** Quedó sin confirmar el recorrido visual en el navegador (redirección al login por sesión vencida) |
| `add-admin-company-verification-ui` (#4) | ✅ Implementado y archivado (2026-11-19); sincronizó `user-auth`. Pantalla `/admin/company-verifications` (motivo opcional al aprobar, obligatorio al rechazar), `requesterName` en la solicitud (sin teléfono) y enlace «Moderación» en `/offers` y `/account` para cuentas administrativas. Quedó sin confirmar el recorrido completo en el navegador (tarea 5.3) |
| `split-tax-id-check-digit` (#4b) | ✅ Implementado y archivado (2026-11-19); migración `V4` |
| `clarify-publisher-eligibility` (#5) | ✅ Implementado y archivado (2026-11-19) |
| `add-whatsapp-contact` (#6) | ✅ Implementado y archivado (2026-11-19); creó el spec `contact-channel`; migración `V5` (`contactEmail` por oferta) |
| `add-service-offer-contact` (#7) | ✅ Implementado y archivado (2026-11-20); sincronizó `job-offers` y `contact-channel`. `GET /offers/{offerId}/contact` entrega el teléfono del autor de un servicio solo a cuentas verificadas, con registro de consultas (migración `V6`) y límite de 30 ofertas distintas por cuenta en 24 h (`APP_CONTACT_REVEAL_DAILY_LIMIT`). En el navegador se confirmó el modo visitante (sin aviso de postulación en servicios); quedó sin confirmar el recorrido como cuenta verificada y como autor (tarea 4.2) |
| `add-offer-close-ui` (#8) | ✅ Implementado y archivado (2026-11-20); sincronizó `job-offers` y `job-applications`. Botón «Cerrar oferta (vacante cubierta)» con confirmación en «Tus ofertas»; estado nuevo `CLOSED` de postulación («Oferta cerrada») que el sistema asigna a las `SUBMITTED` e `IN_REVIEW` al cerrarse la oferta, sea por el autor o por moderación (`ApplicationClosureService`, reutilizable por el #32); migraciones `V7` (restricción) y `V8` (datos). Quedó sin confirmar el recorrido visual en el navegador (tarea 4.2) |
| `add-admin-offer-moderation-actions-ui` (#12) | ✅ Implementado y archivado (2026-11-20); sincronizó `moderation`. `GET /admin/offers?status=` (retira `GET /admin/offers/pending`) y panel de moderación con todos los estados: aprobar y rechazar pendientes, ocultar y cerrar activas e inactivas, restaurar y cerrar ocultas, restaurar rechazadas, con motivo obligatorio, el contenido de la oferta a la vista y un bloque de color con la decisión, su fecha y su motivo en las rechazadas, ocultas y cerradas; enlace «Moderar» desde el detalle para `MODERATOR` y `ADMIN`. Sin migraciones. Quedó sin confirmar el recorrido visual en el navegador (tarea 3.2) |
| `add-public-and-user-dashboards` (#9) | ✅ Implementado y archivado (2026-11-21); creó el spec `home-dashboards` y sincronizó `user-auth` y `job-offers`; sin cambios en el backend. `/` muestra el dashboard público (buscador, categorías, ofertas recientes y llamados a la acción) sin sesión y el de usuario (mis ofertas, mis postulaciones, perfil laboral, avisos de moderación y accesos rápidos, cada sección con su carga y su error) con sesión; layout con cabecera global (`core/layout`) que reemplaza las cabeceras propias de las pantallas de la persona usuaria; `DEFAULT_DESTINATION` pasa a `/`; `/offers` lee `q` y `categoryId` de la dirección; la guía de diseño vive en `/design-guide` solo en desarrollo (reemplazo de archivo en el build de producción). **Cierra el hito A.** Recorrido en el navegador confirmado (tarea 4.2), con las cuentas de `docs/dev-test-users.md` |
| `fix-offer-form-error-handling` (#33) | ✅ Implementado y archivado (2026-11-21); sincronizó `job-offers` y `job-seeker-profiles`; sin cambios en el backend. Corrige el formulario de ofertas, que quedaba en «Guardando…» tras un error (el indicador se apagaba solo en `complete`), y la carga del perfil laboral; valida el rango salarial antes de enviar; los errores de campo se muestran bajo el campo y el error general y el éxito junto al botón (puntos 12 y 13 de `docs/frontend_conventions.md`). Recorrido en el navegador confirmado (tarea 5.2) |
| `add-my-offers-page` (#34) | ✅ Implementado y archivado (2026-11-21); sincronizó `job-offers` y `home-dashboards`; sin cambios en el backend. Recorrido en el navegador confirmado (tarea 4.2). «Mis ofertas» (`/my-offers`) lista las ofertas propias con tipo, estado, municipio y motivo de revisión, filtro por estado en el cliente y las acciones editar, postulaciones y cerrar (movidas desde `/publish-offer`, que queda solo como formulario y enlaza «Ver mis ofertas» tras guardar); «Mis ofertas» en la cabecera y en el dashboard; rótulos de oferta compartidos en `core/offers/offer-labels.ts`. **Siguiente: la Ola 3 (moderación mínima, hito B)** |
| `split-report-categories` (#10) | ✅ Implementado y archivado (2026-11-23); sincronizó `moderation`; migración `V9`. Categorías de reporte por tipo de objetivo (ofertas: sospechosa, información falsa, contenido inapropiado, estafa, spam, prohibido, datos personales, otro; usuarios: suplantación, acoso, comportamiento sospechoso, intento de estafa, datos personales, otro), explicación obligatoria en «Otro» y rótulos en español (`core/moderation/report-labels.ts`). **Se amplió con el contexto para moderar:** cada reporte trae el resumen de su objetivo (`target`, sin teléfono), `GET /admin/reports/{id}/contact` entrega el contacto y registra `CONTACT_OPENED` en el historial, `PATCH /admin/reports/{id}/resolution` acepta `action` (`HIDE`, `CLOSE`, `REJECT`, `SUSPEND`) en una sola transacción, y el panel de ofertas muestra salario, dirección, correo y fechas y abre el detalle desde `?offerId=`. Quedaron sin confirmar los recorridos en el navegador (tareas 4.3, 8.3 y 9.3). Pendientes anotados en `docs/TODO.md`: quitar `authorPhone` y `phone` de `GET /admin/offers` y `GET /admin/accounts`, y «resolver también los demás reportes». |
| `add-report-ui` (#11) | ✅ Implementado y archivado (2026-11-23); sincronizó `moderation`, `job-offers` y `job-applications`; sin migraciones. La oferta pública trae `authorId` y las postulaciones de la empresa `applicantId` (sin teléfonos), y el componente compartido `app-report-action` (formulario inline, categorías por objetivo, «Otro» con explicación, errores de campo bajo el campo) ofrece reportar la oferta y a su autor en el detalle, al postulante en las postulaciones recibidas y la oferta en Mis postulaciones. La cuenta se consulta una sola vez por sesión (`ReporterAccountService`). Quedó sin confirmar el recorrido en el navegador (tarea 5.3). |
| `route-reported-offers-to-review` (#13) | ✅ Implementado y archivado (2026-11-23); sincronizó `moderation` y `job-offers`; sin migraciones. Umbral configurable `APP_MODERATION_OFFER_REPORT_THRESHOLD` (por defecto 3; el documento de producto ya lo dice). Al alcanzarlo, una oferta `ACTIVE` pasa a `PENDING_REVIEW`, deja de ser pública, queda marcada (`reportedForReview`), se registra `SENT_TO_REVIEW` con actor `SYSTEM` y se avisa al autor, con un bloqueo de escritura contra reportes simultáneos. **Cascada:** decidir sobre una oferta (panel, `/review` o resolver un reporte con acción) resuelve sus reportes abiertos: rechazar u ocultar los da por válidos (`RESOLVED`), aprobar o restaurar los descarta y cerrar los descarta con su propio motivo. La tarjeta del panel muestra «Reportada» y «Ver reportes». Quedó sin confirmar el recorrido en el navegador (tarea 4.3). Siguiente: `add-moderation-notices-ui` (#14), archivado después |
| `add-moderation-notices-ui` (#14) | ✅ Implementado y archivado (2026-11-24); sincronizó `moderation` (4 requisitos) y `home-dashboards`; sin migraciones. `GET /notifications/mine/unread-count`, `PATCH /notifications/{id}/read` y `PATCH /notifications/mine/read` (código nuevo `NOTICE_NOT_FOUND`); pantalla «Mis avisos» (`/notices`), enlace «Avisos» con indicador en la cabecera y avisos nuevos/leídos en el dashboard. Quedó sin confirmar el recorrido en el navegador (tarea 5.3). Siguiente: `add-company-verification-revocation` (#14b), archivado después |
| `add-company-verification-revocation` (#14b) | ✅ Implementado y archivado (2026-11-27); sincronizó `user-auth` (5 requisitos), `job-offers` (2) y `moderation` (1); migración `V10` (estado `REVOKED`). `PATCH /admin/company-verifications/{id}/revocation` y `GET /admin/company-verifications?status=` (código nuevo `VERIFICATION_NOT_REVOCABLE`): en una transacción la verificación pasa a `REVOKED`, la cuenta pierde `EMPLOYER`, sus ofertas `JOB` activas pasan a `INACTIVE` con el motivo, la empresa recibe un aviso y el historial registra `COMPANY_VERIFICATION_REVOKED` e `INACTIVATED`. La empresa vuelve a solicitar con la misma fila y recupera cada oferta guardándola (`PENDING_REVIEW`). Pantalla de moderación con filtro «Pendientes» / «Verificadas» y «Revocar verificación»; la pantalla de la empresa muestra «Verificación revocada». Quedó sin confirmar el recorrido en el navegador (tarea 6.3). Los escenarios «La empresa pierde el rol» de #36 y #37 pasan a ser ciertos. Pendientes anotados en `docs/TODO.md`. **La Ola 3 está completa. Siguiente: `fix-offer-apply-eligibility` (#36), archivado después** |
| `fix-offer-apply-eligibility` (#36) | ✅ Implementado y archivado (2026-11-27); sincronizó `job-applications` (1 modificado y 3 requisitos nuevos) y `home-dashboards` (2 modificados); sin migraciones. Único código nuevo: `EMPLOYER_CANNOT_APPLY` (`403`). `POST /applications` rechaza a las cuentas con el rol `EMPLOYER` (leído de la cuenta, no del token) después de las reglas de la oferta y antes del duplicado; `GET /applications/mine` acepta el filtro `offerId`. El detalle de la oferta decide su zona de acción con un único estado (`applyActionState`): servicio, visitante, cargando, autora («Esta es tu oferta»), empresa, ya postulada (con el estado de la postulación) y no disponible. «Mis postulaciones» se oculta a las empresas en la cabecera, el dashboard y la ruta (`notEmployerGuard`). Recorrido en el navegador confirmado (tarea 6.3). Quedaron en `docs/TODO.md`: volver a postularse tras retirar y rechazar en el servidor las postulaciones a ofertas `SERVICE`. Siguiente: `add-role-based-navigation` (#37), archivado después |
| `add-role-based-navigation` (#37) | ✅ Implementado y archivado (2026-11-27); sincronizó `home-dashboards` (1 requisito modificado, «Navegación global»); sin cambios en el backend ni migraciones. La cabecera recorre una tabla de perfiles de navegación (`guest`, `member`, `employer`, `staff`) que fija qué enlaces ve cada uno, con la precedencia personal de moderación, empresa y persona común; una cuenta con varios roles usa un único perfil. Los roles salen de `AccountRolesService` (una sola consulta de `GET /me` por sesión) y la plantilla no tiene condiciones por rol. Mientras cargan los roles solo se ven los enlaces comunes y, si la consulta falla, los de persona común. Se eliminó `app-admin-link`. La empresa no ve «Mis postulaciones» ni «Mi perfil laboral»; el personal de moderación ve solo «Oportunidades», «Moderación», «Avisos» y «Mi cuenta». Es solo navegación: no bloquea direcciones. Quedaron en `docs/TODO.md`: unificar la navegación de las pantallas administrativas y que `ReporterAccountService` reutilice `AccountRolesService`. **Siguiente: la Ola 4 (sanciones), empezando por `add-user-warnings` (#15), archivado después |
| `add-user-warnings` (#15) | ✅ Implementado y archivado (2026-11-27); sincronizó `moderation` (5 requisitos); sin migraciones. `POST /admin/accounts/{id}/warnings` (código nuevo `ADMIN_WARNING_FORBIDDEN`): registra la acción `WARN` en el historial y avisa a la persona (`USER` / `WARN`) en una transacción, sin cambiar el estado de la cuenta ni cerrar sus sesiones; solo un administrador advierte a otro. **Las advertencias de una cuenta son sus acciones `WARN` del historial** (`warningCount`, sin columna ni migración), que informan el listado de cuentas, la suspensión y la restauración; para ello el listado de cuentas pasó de `auth` a `moderation` (misma ruta). La pantalla de cuentas muestra «Advertencias: N» y «Advertir», y se corrigió para cumplir los puntos 12 y 13 de las convenciones. El recorrido en el navegador (tarea 4.3) se confirmó al archivar. **El nivel de sanción y si una advertencia manual cuenta como escalón son de #17**; el `textarea` compartido de «Advertir» lo reemplaza #40. Siguiente: `add-action-dialogs` (#40), archivado después |
| `add-action-dialogs` (#40) | ✅ Implementado y archivado (2026-11-27); creó el spec `action-feedback` (7 requisitos) y sincronizó `moderation` (1 modificado y 1 nuevo); solo frontend, sin migraciones. **Decidido: modal para pedir y confirmar una acción sobre un registro y toast para informar el resultado.** `ActionDialogService.open(config)` (con `reason`, `body` como `TemplateRef` enlazado con `let-busy="busy"`, `canConfirm`, `returnFocus`, `run` y `successMessage`) devuelve un `Observable` que emite el resultado una vez y completa sin emitir al cancelar; el diálogo es un `<dialog>` nativo y es dueño del envío, del error, del cierre bloqueado, del foco y del toast. `ToastService` y `app-toast-host`, montado en la raíz fuera del layout, informan el resultado (éxito con `role="status"` que se cierra a los 5 s, fallo con `role="alert"` que se queda). `/admin/users` es el primer uso y reemplazó el `textarea` compartido; hay un catálogo de variantes en `/design-guide` y el punto 14 de `frontend_conventions.md`. El recorrido en el navegador (tarea 4.2) se confirmó al archivar. **Siguiente: `add-temporary-suspension-ui` (#16) o `add-admin-moderation-history-ui` (#18)** |
| `unify-action-feedback` (#41) y `unify-personal-action-feedback` (#42) | ✅ Implementados y archivados (2026-12-03); ninguna pantalla conserva el patrón anterior y `npm run check:feedback` (13 pantallas, en `pretest`) impide volver a él. Las tareas de recorrido en el navegador (6.2 y 8.2) quedaron sin ejecutar |
| Los otros 18 | 📝 Solo tienen `proposal.md`, incluido `add-owner-offer-detail` (#35), `add-admin-mfa-totp`, `localize-domain-labels` (#30), `add-ui-transitions` (#31) y `add-offer-lifecycle-expiration` (#32), todos de la Ola 7, y los tres de alcance a futuro `add-company-verification-documents` (#38, Ola 6), `add-list-pagination-and-filters` (#39), este último de la Ola 7. Después, el resto del plan |

Un change con solo `proposal.md` necesita `/opsx:propose <nombre>` (genera specs, diseño y tareas) antes de `/opsx:apply <nombre>`.

## Vista general

```
OLA 0  Contrato de la API  [COMPLETA]
 U1 standardize-api-errors --> U2 standardize-api-responses      U3 fix-profile-search-without-query
        |
        v
OLA 1  Acceso operable [COMPLETA] OLA 2  Flujo principal               OLA 3  Moderacion minima
 recovery-ui (hecho)               company-verification-ui              split-report-categories
 logout-ui (hecho)                 clarify-publisher-eligibility        report-ui
 harden-admin-sessions (hecho)     whatsapp-contact                     route-reported-offers-to-review
        |                          service-offer-contact                moderation-notices-ui
        v                          offer-close-ui                              |
   [bootstrap listo]               admin-offer-moderation-actions-ui           |
        |                          public-and-user-dashboards                  |
        |                                  |                                   v
        +--------------------------------->+---- HITO A: piloto funcional      |
                                                                               |
OLA 4  Sanciones                   OLA 5  Calidad de publicacion        OLA 6  Apertura al publico
 user-warnings                      limit-review-to-new-publishers       sms-verification-provider
 temporary-suspension-ui            sensitive-word-review                admin-mfa-totp
 automatic-temporary-suspension     author-verification-on-offers         appeal-ui
 admin-moderation-history-ui        address-to-verified-users            admin-appeals-ui
                                                                         company-verification-documents
        |                                  |                                   |
        +---- HITO B: moderacion operativa +                                   +---- HITO C: abrir al publico

OLA 7  Crecimiento (en cualquier momento tras el hito A, segun prioridad)
 admin-metrics   support-per-entity-deployment   offer-lifecycle-expiration (tras offer-close-ui)
 list-pagination-and-filters   unify-action-feedback (hecho)   unify-personal-action-feedback (hecho)
 (profile-search-ui, action-dialogs: hecho)
```

## Hitos

| Hito | Se alcanza al terminar | Qué permite |
|---|---|---|
| **A. Piloto funcional** | Olas 0 y 1 (✅ completas) y 2 (la Ola 0 iba primero: cada pantalla nueva se construye sobre el contrato de la API) | Un grupo cerrado y conocido se registra, una empresa se verifica, publica, otras personas se postulan y se contactan por WhatsApp. El operador entrega los códigos a mano y modera desde el panel de moderación, que lista todas las ofertas y permite aprobar, rechazar, ocultar, restaurar y cerrar (#12). |
| **B. Moderación operativa** | Olas 3 y 4 | Cualquier usuario reporta, las ofertas muy reportadas pasan a revisión, los avisos llegan al afectado y hay sanciones progresivas auditables. |
| **C. Abrir al público** | Ola 6 (más las olas 3 a 5 recomendadas) | Códigos por SMS reales, MFA obligatorio para administradores y apelaciones para suspendidos sin sesión. |

---

## Ola 0 · Contrato de la API ✅ completa

Estado: U1, U2 y U3 están implementados y archivados (2026-11-18). El spec `api-contract` rige para todo endpoint nuevo o existente. Lo que sigue en esta sección se conserva como contexto de por qué se hizo primero.

Objetivo: que toda respuesta del backend, de error o de éxito, tenga una forma única y predecible, de modo que el frontend no adivine nada. Una auditoría del backend en ejecución (2026-11-14) mostró que hoy no ocurre: los errores de servicios llegan sin mensaje, hay dos formas de cuerpo de error, la paginación expone la estructura interna de Spring y hay endpoints con códigos y cuerpos distintos para acciones equivalentes.

**Es urgente porque cada pantalla que se construya después se apoyará en este contrato.** Hacerlo al final obligaría a reescribir las pantallas. La regla ya rige para los changes nuevos (ver `openspec/config.yaml`).

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| U1 ✅ | `standardize-api-errors` | Ninguna | — | Archivado. Su cuerpo de error plano lo reemplaza el sobre de U2 |
| U2 ✅ | `standardize-api-responses` | **U1 archivado** (el spec `api-contract` nace en U1) | — | Archivado. Todas las colecciones se paginan, las acciones de estado devuelven el recurso, las acciones sin resultado responden `200` con `data` nulo y la verificación de empresa responde `201` |
| U3 ✅ | `fix-profile-search-without-query` | Ninguna | — | Archivado |

Notas:
- **U1 primero.** Define el cuerpo de error y el catálogo de códigos que usará todo lo demás; incluye el cambio del interceptor del frontend. Es la pieza con más impacto: hoy casi todo error de negocio se muestra como "Ocurrió un error al procesar la solicitud."
- **U2 después de archivar U1.** Completa el spec `api-contract`: un sobre único `ApiResponse<T>` `{ data, code, msg, details, timestamp, path }` para éxito y error, con el estado solo en la cabecera; toda colección paginada; `201` al crear; acciones de estado que devuelven el recurso; acciones sin resultado con `200` y `data` nulo (no hay `204`); tipos coherentes; `id` y `roles` en `GET /me`.
- **U3 era independiente y pequeño:** `GET /api/profiles` sin `q` respondía 500. Se corrigió antes de `add-profile-search-ui`.
- **Efecto en los demás changes.** `add-password-recovery-ui` (códigos inválidos o vencidos), `add-report-ui` (409 y 400 con campos) y las demás pantallas deben leer `code` y `details` en lugar de adivinar por el estado HTTP. `add-admin-moderation-history-ui` debe usar el cuerpo de paginación de U2.
- Backend y frontend se despliegan juntos: ambos cambios rompen la forma anterior, que solo consume este frontend.

## Ola 1 · Acceso operable (hito A) ✅ completa

Estado: los tres changes están implementados y archivados (2026-11-18 y 2026-11-19). Lo que sigue se conserva como contexto.

Objetivo: que el operador pueda crear al primer administrador y que este pueda entrar y operar con seguridad.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| — | `bootstrap-platform-admin` ✅ archivado | `add-placeholder-verification-sender` ✅ | — | Quién es el operador técnico |
| 1 ✅ | `add-password-recovery-ui` | Canal de entrega de códigos ✅ | `bootstrap-platform-admin`, **U1** (lee `code` en los errores de código inválido o vencido) | Ninguna |
| 2 ✅ | `add-logout-ui` | Ninguna | `add-public-and-user-dashboards` (layout) | Archivado. El botón vivía en cada pantalla; con el layout global del #9 vive en su cabecera (las pantallas administrativas conservan el suyo) |
| 3 ✅ | `harden-admin-sessions` | Ninguna | `bootstrap-platform-admin` | Archivado. Decidido: tope de 8 h y token de acceso de 5 min, mismos valores para `MODERATOR`, y se acepta el margen de 5 min tras cerrar sesión (el estado de la cuenta ya se verifica en cada petición) |

Notas:
- Sin el #1 el primer administrador solo puede entrar por la API. Despliégalo antes de crear al administrador en producción. Está implementado y archivado (2026-11-18): pantallas `/recovery` y `/recovery/confirm`; el recorrido visual en el navegador quedó sin confirmar.
- El #1 cambia el destino por defecto del login de `/account` a `/offers` (aplica a todos los inicios de sesión). El #9 creó el landing en `/` y cambió la constante `DEFAULT_DESTINATION` (`core/navigation/default-destination.ts`) a `/`: la usan el login, el cierre de sesión, `guestGuard`, `adminGuard` y la ruta `**`.
- El #3 agregó `refresh_tokens.session_started_at` con la migración `V3`. Los valores de sesión privilegiada se configuran con `SECURITY_SESSION_PRIVILEGED_*` (ver [deploy-render.md](deploy-render.md)) y su duración por rol está en [api.md](api.md). Con él, una sesión `ADMIN` vencida lleva al inicio de sesión con el aviso «Tu sesión venció»; el recorrido visual en el navegador quedó sin confirmar.

## Ola 2 · Flujo principal (hito A)

Objetivo: el recorrido registro → verificar empresa → publicar → postularse → contactar.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| 4 ✅ | `add-admin-company-verification-ui` | `bootstrap-platform-admin` (sin administrador no hay pantalla utilizable) | — | Archivado. NIT: consulta manual en el RUES en el MVP, sin adjuntos |
| 4b ✅ | `split-tax-id-check-digit` | **#4** | Antes del #5 | Archivado. NIT o RUT con número y dígito de verificación separados; DV validado solo por formato en el MVP |
| 5 ✅ | `clarify-publisher-eligibility` | **#4** | #4b | Archivado. RUT cuenta como NIT; sin ofertas existentes; revocar va en `add-company-verification-revocation` (ver Ola 3) |
| 6 ✅ | `add-whatsapp-contact` | Ninguna | #5 | Archivado. `contactEmail` por oferta (solo `JOB`) |
| 7 ✅ | `add-service-offer-contact` | **#6** (reutiliza `contact-channel`) | — | Archivado. Decidido: 30 contactos distintos por cuenta en 24 h, configurable |
| 8 ✅ | `add-offer-close-ui` | Ninguna | — | Archivado. Decidido: al cerrar la oferta (autor o moderador) sus postulaciones `SUBMITTED` e `IN_REVIEW` pasan al estado nuevo `CLOSED`; el aviso es el estado visible; cerrar ofertas `INACTIVE` va en el #32. Incluye backend, migración `V7` y los specs `job-offers` y `job-applications` |
| 12 ✅ | `add-admin-offer-moderation-actions-ui` | Ninguna | #8 (el cierre de moderación cierra también las postulaciones abiertas) | Archivado. Decidido: el panel lista todas las ofertas con filtro por estado (por defecto `PENDING_REVIEW`) y ofrece, según el estado, aprobar o rechazar, ocultar, restaurar y cerrar con motivo; enlace «Moderar» desde el detalle para `MODERATOR` y `ADMIN`. Movido desde la Ola 3: sin él una oferta aprobada no puede retirarse desde la interfaz |
| 9 ✅ | `add-public-and-user-dashboards` | #2 ✅ (el botón de cerrar sesión pasa a su layout) | #4 a #8 y #12 | Archivado (2026-11-21). Decidido: el dashboard público no lleva métricas (quedan para `add-admin-metrics`); la guía de diseño solo existe en desarrollo; un solo change con layout, ambos dashboards y los avisos de moderación; los avisos no distinguen leídos porque no hay endpoint para marcarlos |
| 33 ✅ | `fix-offer-form-error-handling` | Ninguna | #9 (detectado en su recorrido); antes de `add-my-offers-page` | Archivado (2026-11-21). Decidido: `finalize()` en las suscripciones de publicar oferta y perfil laboral; rango salarial validado en el formulario; errores de campo bajo el campo y error general junto al botón; solo frontend |
| 34 ✅ | `add-my-offers-page` | `add-public-and-user-dashboards` ✅ (modifica `home-dashboards`) | #33 | Archivado (2026-11-21). Decidido: página propia `/my-offers` solo frontend (sin conteo de postulaciones ni filtro en el servidor); filtro por estado en el cliente; conserva el motivo de revisión que ya mostraba «Tus ofertas»; tras guardar, el formulario enlaza «Ver mis ofertas» |
| 35 | `add-owner-offer-detail` | **#34** (enlace «Ver detalle» desde sus filas) | — | Solo proposal. Detalle de la oferta propia en solo lectura y en cualquier estado (información, postulaciones, postulantes y acciones); corrige el enlace «← Volver a la oferta» de «Postulaciones recibidas», que da 404 con ofertas cerradas. No bloquea el hito A. Pendiente: endpoint propio o reutilizar `GET /offers/mine`, ruta, y si los postulantes se embeben o se enlaza la página actual |
| 36 ✅ | `fix-offer-apply-eligibility` | **#14** archivado (ambos modifican `home-dashboards`) | #9 (el detalle de la oferta) | Archivado (2026-11-27). Decidido: La empresa, la autora de la oferta, quien ya se postuló (en cualquier estado) y las ofertas `SERVICE` dejan de ver «Postularme»; `GET /applications/mine` acepta el filtro `offerId`. Una cuenta con rol `EMPLOYER` no puede postularse a ninguna oferta (`403 EMPLOYER_CANNOT_APPLY`, regla leída de la cuenta) y no ve «Mis postulaciones» |

Notas:
- **Orden peligroso:** si el #5 llega antes que el #4, nadie puede publicar ofertas `JOB`, porque nadie llega a `EMPLOYER`.
- El #9 es grande (layout + dos dashboards + capability nueva). Se entregó completo en un solo change, con los avisos de moderación incluidos (el backend ya existía).
- El #5 ya no migra datos: no hay ofertas reales y se despliega desde cero.

## Ola 3 · Moderación mínima (hito B)

Objetivo: que los reportes tengan entrada real y consecuencias visibles.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| 10 ✅ | `split-report-categories` | Ninguna | Antes del #11 | Archivado (2026-11-23). Decidido: se conservan `ILLEGAL` (solo ofertas) y `PRIVACY` (ofertas y usuarios); migración `V9`. Ampliado con resumen del objetivo, contacto auditado y resolver con acción |
| 11 ✅ | `add-report-ui` | Ninguna | **#10** ✅ (el formulario usa las categorías nuevas y `core/moderation/report-labels.ts`) | Archivado (2026-11-23). Decidido: se reporta al autor desde la oferta y al postulante desde las postulaciones recibidas, exponiendo `authorId` y `applicantId`; además, la oferta desde Mis postulaciones |
| 13 ✅ | `route-reported-offers-to-review` | Ninguna | **#11** ✅ (sin reportes reales no hay umbral que alcanzar) | Archivado (2026-11-23). Decidido: umbral configurable con 3 por defecto, la oferta pasa a `PENDING_REVIEW` y la decisión del moderador cascada a todos sus reportes abiertos, también al resolver un reporte con acción |
| 14 ✅ | `add-moderation-notices-ui` | Ninguna | #9 (indicador en el layout) | Archivado (2026-11-24). Decidido: la cuenta suspendida sin sesión no ve su aviso; se pospone a `add-appeal-ui` (#25), que lo diseñará una sola vez junto con cómo apela quien está suspendido. «Mis ofertas» no cambia (estado y motivo ya se ven) |
| 14b ✅ | `add-company-verification-revocation` | **#5** | #14 ✅ (el aviso al autor usa los avisos de moderación) | Archivado (2026-11-27). Decidido: las ofertas `JOB` activas pasan a `INACTIVE` con aviso y se recuperan editándolas tras reverificarse (vuelven a `PENDING_REVIEW`); la cuenta puede volver a solicitar con la misma fila; revocan `ADMIN` y `MODERATOR`. Migración `V10`. La restauración automática y el cierre por plazo son del #32 |

Notas:
- El #12 (`add-admin-offer-moderation-actions-ui`) se movió a la Ola 2 porque el piloto del hito A modera con esa pantalla y necesita poder ocultar y cerrar ofertas ya publicadas.
- El #13 alimenta las sanciones: al rechazar u ocultar una oferta, sus reportes abiertos se resuelven como válidos (`RESOLVED`) y cuentan para la Ola 4; aprobar, restaurar o cerrar los descarta.
- El #10 incorporó el contexto para moderar: resolver un reporte con acción (`HIDE`, `CLOSE`, `REJECT`, `SUSPEND`) deja el reporte en `RESOLVED`, así que cuenta como válido para el #13 y la Ola 4. El #18 (`add-admin-moderation-history-ui`) debe rotular la acción `CONTACT_OPENED` del historial.

## Ola 4 · Sanciones (hito B)

Objetivo: advertencias y suspensiones progresivas, con historial legible.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| 15 ✅ | `add-user-warnings` | Ninguna | #14 ✅ (reutiliza `ModerationNotice`) | Archivado (2026-11-27). Decidido: es solo el evento (`WARN` más aviso más historial más conteo); el conteo sale del historial, sin migración; solo en la pantalla de cuentas. Si una advertencia manual cuenta como escalón pasa al #17; confirmar la lectura no se exige (el aviso ya guarda `readAt`) |
| 16 | `add-temporary-suspension-ui` | Ninguna | Antes del #17 | Duraciones predefinidas (1, 7, 30 días) o fecha libre |
| 17 | `add-automatic-temporary-suspension` | **#15** (la advertencia es el primer escalón) | #16, #13. Debe **excluir cuentas `ADMIN`** | Valor de K; si cuentan reportes abiertos o validados; si el nivel caduca; si las sanciones manuales avanzan el nivel |
| 18 | `add-admin-moderation-history-ui` | Ninguna | #17 (más acciones que mostrar) | ¿Visible para `MODERATOR` o solo `ADMIN`? Debe mostrar actores que no son un id (`SYSTEM_BOOTSTRAP`) |

## Ola 5 · Calidad de publicación

Objetivo: que la revisión previa y la información de cada oferta sean las correctas.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| 19 | `limit-review-to-new-publishers` | Ninguna | Olas 3 y 4 (usa "sin sanciones activas") | ¿Un usuario que sale de una suspensión vuelve a requerir revisión? |
| 20 | `add-sensitive-word-review` | Ninguna | **#19** (ambos deciden el estado inicial de la oferta) | Lista inicial de términos; UI o configuración; ¿"otros" siempre a revisión? |
| 21 | `show-author-verification-on-offers` | Ninguna | #4 | ¿Mostrar `companyName` en lugar del nombre de la persona? |
| 22 | `show-address-to-verified-users` | Ninguna | Seguido del #21 | Visibilidad de la referencia general y de la dirección de la empresa |

Notas:
- Los #21 y #22, junto con `contactEmail` del #6, modifican `PublicOfferResponse`. **No los implementes en paralelo**: hazlos uno tras otro.
- El #22 migra el campo `address` (Flyway) y el #20 necesita una semilla de términos antes de abrir la plataforma.

## Ola 6 · Apertura al público (hito C)

Objetivo: lo que es obligatorio antes de que cualquier persona pueda registrarse sin que un operador le pase el código.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| 23 | `add-sms-verification-provider` | Canal de entrega ✅ | — | Elegir proveedor; quién asume el costo |
| 24 | `add-admin-mfa-totp` | `bootstrap-platform-admin`, `add-password-recovery-ui` (#1) | `harden-admin-sessions` ✅ (#3) | Qué pasa con los admins existentes al activar `required`; cantidad de códigos de respaldo; cómo se cierra la ventana de la inscripción inicial |
| 25 | `add-appeal-ui` | **#23** (apelación sin sesión con código) | #14 | ¿Evidencia solo texto? ¿Cómo apela quien está suspendido? Apela desde `/my-offers` (#34) |
| 26 | `add-admin-appeals-ui` | **#25** | — | Ninguna propia |
| 38 | `add-company-verification-documents` | **#4**, **#5** y **#14b** archivados (reutiliza la misma solicitud y el reenvío tras un rechazo o una revocación) | #29 (el modo y el almacenamiento por entidad) y #18 (rotular `DOCUMENT_OPENED`) | Solo proposal (alcance a futuro). La solicitud admite PDF opcionales u obligatorios por configuración (`OFF`, `OPTIONAL`, `REQUIRED`) y moderación los abre auditados. **Modifica `api-contract`**: la descarga binaria sería una excepción acotada al sobre `ApiResponse`. Pendiente: dónde se guardan (recomendado PostgreSQL), una sola petición multipart, retención y qué documentos se piden |

Notas:
- Los #23 y #24 son independientes entre sí y pueden hacerse en paralelo.
- Al terminar el #23 se retira el canal provisional por log y el procedimiento manual de `deploy-render.md`.
- Activar `SECURITY_ADMIN_MFA_REQUIRED=true` (#24) es parte de abrir al público.
- El #38 no bloquea la apertura: arranca en `OPTIONAL` en el piloto y se pasa a `REQUIRED` al abrir al público, por instancia.

## Ola 7 · Crecimiento

Pueden hacerse en cualquier momento después del hito A, según prioridad.

| # | Change | Depende de (duro) | Conviene después de (suave) | Decisión pendiente en su proposal |
|---|---|---|---|---|
| 27 ✅ | `add-profile-search-ui` | — (archivado) | — | Archivado el 2026-11-18. Decidido: cualquier usuario autenticado busca; la búsqueda no ofrece contacto (la iniciativa es siempre del trabajador); el nombre se recorta en el backend. Ya no depende de #6 ni #7 |
| 28 | `add-admin-metrics` | Ninguna | Olas 3 y 4 (más datos) | Qué métricas son imprescindibles; si hay una versión pública; si se exporta a CSV |
| 29 | `support-per-entity-deployment` | `bootstrap-platform-admin` ✅ | #23 (credenciales SMS por entidad), #9 (layout con marca), #24 (emisor y clave de MFA por entidad) | La marca se define por variables de entorno o desde la interfaz. **Adelántalo si ya hay una segunda entidad esperando** |
| 30 | `localize-domain-labels` | Ninguna | `add-admin-company-verification-ui` (#4) | Alcance de la primera entrega (roles y estado de cuenta en `/admin/users`; reportes y estado de oferta propia); textos exactos y cómo mostrar varios roles. Decidido: `CLOSED` se distingue por tipo de oferta («Vacante cerrada» en empleos, «Cerrada» en servicios), lo que modifica `job-offers`; el estado crudo de las ofertas en «Mis ofertas» y en el dashboard se acepta hasta este change |
| 31 | `add-ui-transitions` | Ninguna | `add-admin-company-verification-ui` (#4) | Mecanismo (CSS o módulo de animaciones de Angular); alcance de la primera entrega; duraciones y curvas; cómo probarlo sin specs lentos |
| 32 | `add-offer-lifecycle-expiration` | **#8** (el estado `CLOSED` de postulación y su efecto al cerrar) | Ola 4 (sanciones: suspensión) | Decidido: al suspender o desactivar al autor sus ofertas `ACTIVE` pasan a `INACTIVE`; se restauran si vuelve antes de 30 días y si no se cierran solas; el ban permanente (suspensión sin fecha de fin) las cierra de inmediato; solo se tocan las `ACTIVE` y una cuenta desactivada que se reactiva restaura igual. Introduce el primer job programado. El estado `INACTIVE` se rotula en `/my-offers` (#34) |
| 37 ✅ | `add-role-based-navigation` | **#36** ✅ y #14 ✅ archivados (los tres modifican `home-dashboards`) | #9 (la cabecera global) | Archivado (2026-11-27). La cabecera se arma con una tabla por perfil (`guest`, `member`, `employer`, `staff`), con una sola consulta de roles; el personal de moderación ve solo «Moderación», «Avisos» y «Mi cuenta» (más «Oportunidades»), y la empresa no ve «Mis postulaciones» ni «Mi perfil laboral». Solo navegación: no bloquea rutas. Decisión de producto: si el moderador conserva «Oportunidades» |
| 39 | `add-list-pagination-and-filters` | Ninguna | Antes del #18, el #26 y el #35 (traen listados nuevos); #30 (rótulos de los filtros) | Solo proposal (alcance a futuro). Nueve listados cargan hoy la colección completa con `getAllPages` y casi no filtran; el servidor ya pagina todo. Un componente de paginación compartido, filtros en el servidor y el estado en la URL. Pendiente: partirlo (moderación primero), tamaño de página, búsqueda por teléfono en cuentas |
| 40 ✅ | `add-action-dialogs` | Ninguna | Antes del #16, el #26 y el #38 (traen acciones nuevas por registro); #31 (animación del diálogo y del toast) | Archivado (2026-11-27). Decidido: modal para pedir y confirmar una acción sobre un registro y toast para el resultado (`openspec/config.yaml`); servicio con configuración y `<dialog>` nativo, sin dependencias. Estrenado en `/admin/users`; el resto lo migra el #41 |
| 41 ✅ | `unify-action-feedback` | **#40** ✅ (los componentes ya existen) | Antes del #16, el #26 y el #38; coordinado con el #39 (tocan las mismas pantallas: no en paralelo) y con el #30 (cambia sus textos) | Primera de dos partes: la **moderación**. ✅ Implementado y archivado (2026-12-03); la tarea 6.2 (recorrido en el navegador) quedó sin ejecutar: `/admin/reports`, `/admin/offers`, `/admin/company-verifications` y `/admin/categories` piden y confirman en el diálogo y informan con el toast; renombrar una categoría pasó de `window.prompt` a un diálogo con su campo; una decisión que otra persona ya resolvió se informa con un toast y retira la fila. Nueva comprobación (`npm run check:feedback`, antes de `npm test`) que hace fallar el build si una pantalla cubierta vuelve a un `textarea` de motivo, a una señal de mensaje fijo o a `window.prompt`. Modifica `moderation`, `user-auth` y `action-feedback` |
| 42 ✅ | `unify-personal-action-feedback` | **#41** ✅ (la comprobación que amplía) | Antes del #39 en «Mis ofertas» y las postulaciones recibidas; coordinado con el #30 | ✅ Implementado y archivado (2026-12-03); la tarea 8.2 (recorrido en el navegador) quedó sin ejecutar. Sincronizó `moderation`, `job-offers`, `job-applications`, `job-seeker-profiles`, `user-auth` y `action-feedback`. Segunda parte: lo **personal**. Cerrar una oferta propia, aceptar y no seleccionar una postulación y reportar usan el diálogo; los resultados de cuenta, solicitud de verificación, publicar, perfil laboral y registro, el toast (el de `/register` sobrevive a la navegación a `/login`). `app-report-action` deja un marcador persistente «Reportado» y «Ver mis ofertas» queda como enlace tras guardar. El diálogo admite `reason.required` como señal. La comprobación (`npm run check:feedback`) cubre ya 13 pantallas, con los `<textarea` de publicar y perfil como excepciones declaradas. Modifica `moderation`, `job-offers`, `job-applications`, `job-seeker-profiles`, `user-auth` y `action-feedback` |

- El #39 y el #40 no tienen dependencias duras y conviene hacerlos antes de agregar más listados y acciones por registro: el #18, el #26 y el #35 traen listados; el #16, el #26 y el #38 traen acciones.
- **El #41 depende del #40** (el modal y el toast) y toca las mismas pantallas que el #39: no los hagas en paralelo. Orden recomendado: #40 ✅, #41 ✅, #42 ✅ y después #39, porque simplificar las acciones aligera las tarjetas que luego se paginan. Con el #40 archivado, un change nuevo usa directamente el servicio de diálogos y el toast, y el patrón anterior ya no sobrevive en ninguna pantalla (#41 y #42 archivados; `openspec/config.yaml`).

---

## Dependencias duras en resumen

```
standardize-api-errors --> standardize-api-responses      (el spec api-contract nace en el primero)
standardize-api-errors / -responses --> (suave) toda pantalla nueva: leen code, details y el cuerpo paginado
(hechos: fix-profile-search-without-query --> add-profile-search-ui --> add-profile-search-filters)

add-placeholder-verification-sender (hecho)
   +--> bootstrap-platform-admin (hecho) --+--> add-admin-company-verification-ui --> clarify-publisher-eligibility
   |                                       +--> add-admin-mfa-totp
   |                                       +--> support-per-entity-deployment
   +--> add-password-recovery-ui ----------+--> add-admin-mfa-totp

add-whatsapp-contact --> add-service-offer-contact
add-offer-close-ui --> add-offer-lifecycle-expiration
add-logout-ui (hecho) --> add-public-and-user-dashboards
add-user-warnings --> add-automatic-temporary-suspension
add-sms-verification-provider --> add-appeal-ui --> add-admin-appeals-ui
(hecho: add-action-dialogs) --> unify-action-feedback (moderacion) --> unify-personal-action-feedback   (hecho: modal, toast y migracion de moderacion y de lo personal)
```

## Reglas para no tropezar

1. **Un change a la vez**, en este ciclo: `/opsx:propose` → revisión → `/opsx:apply` → `/opsx:archive`. Archiva cada change antes de empezar el siguiente que modifique el mismo spec, para que las deltas apliquen sobre el spec principal.
2. **Migraciones de Flyway.** Varios changes agregan una (`add-admin-mfa-totp`, `split-report-categories`, `clarify-publisher-eligibility`, `show-address-to-verified-users`, `limit-review-to-new-publishers`, `add-automatic-temporary-suspension`, `add-sensitive-word-review`, `add-whatsapp-contact`, entre otros). El número de versión se asigna al implementar, en orden (`V2` a `V10` ya están usadas, por `add-profile-search-filters`, `harden-admin-sessions`, `split-tax-id-check-digit`, `add-whatsapp-contact`, `add-service-offer-contact` y `add-offer-close-ui` (`V7` y `V8`), `split-report-categories` (`V9`) y `add-company-verification-revocation` (`V10`); la siguiente es `V11`); sigue [database-migrations.md](database-migrations.md).
3. **Proposals con texto desactualizado.** Al ejecutar `/opsx:propose` sobre ellos, corrige:
   - `add-whatsapp-contact` y `add-service-offer-contact` piden archivar `initial-project-setup`: ya está archivado.
   - `split-report-categories` dice que no hay Flyway: ya existe, y la migración de categorías es una migración versionada.
   - `clarify-publisher-eligibility` y `show-address-to-verified-users` piden "scripts SQL" previos al despliegue: pasan a ser migraciones.
4. **Compromisos entre changes ya registrados:** `add-automatic-temporary-suspension` debe excluir cuentas `ADMIN`, y `add-admin-moderation-history-ui` debe mostrar actores que no son un id de cuenta (ver [TODO.md](TODO.md)).
5. **Tras cada ola**, ejecuta la suite completa del backend y recorre el flujo en Compose antes de pasar a la siguiente.
6. **Contrato de la API.** Todo endpoint, nuevo o existente, cumple el contrato de errores y respuestas: cuerpo de error único con `code` estable, entradas inválidas como 400 (nunca 500), toda respuesta como sobre `ApiResponse<T>`, toda colección paginada dentro de `data`, `201` al crear y `200` con `data` nulo en acciones sin resultado. Está declarado en `openspec/config.yaml` (contexto y reglas de `proposal`, `specs`, `design` y `tasks`), de modo que `/opsx:propose` lo exige en cada change; la definición normativa es el spec `api-contract` (U1 y U2 ya están archivados). Un change que necesite apartarse debe justificarlo y actualizar el contrato.
7. **Operación del piloto.** Mientras no exista el #23, el operador entrega los códigos a mano: ver [deploy-render.md](deploy-render.md) y [ops-admin-recovery.md](ops-admin-recovery.md).

## Cómo mantener este documento

- Al archivar un change, márcalo ✅ en "Estado actual" y en su ola.
- Si cambias el orden de una ola, actualiza también el diagrama y la sección de dependencias duras.
- Las decisiones pendientes de cada tabla salen de los proposals y de [TODO.md](TODO.md); cuando se resuelvan, quítalas de aquí.
