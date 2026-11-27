# TODOs y decisiones pendientes

Resumen de lo que falta definir para cerrar los gaps entre `docs/MVP Portal de trabajo Pto Asis.md` y lo implementado. Cada gap tiene un change en `openspec/changes/<nombre>/proposal.md`.

Leyenda: 🔴 bloquea producción o el flujo principal · 🟡 decisión de producto · ⚪ menor (se puede aplicar la recomendación)

---

## 1. Producción

### `add-sms-verification-provider` 🟡 (pospuesto: fuera del MVP)
Sin proveedor de SMS no hay entrega automática de códigos. Para el MVP (piloto cerrado) el change `add-placeholder-verification-sender` agrega un canal **provisional** (`APP_VERIFICATION_SENDER=log`) que escribe los códigos en el log para que un operador los entregue a mano (procedimiento en `docs/deploy-render.md`). Este change lo reemplaza: agrega el valor `sms`, y el canal `log` y el procedimiento manual se retiran. Antes de abrir al público es obligatorio; mientras tanto quedan fuera del MVP `add-appeal-ui` y `add-admin-appeals-ui`.
- [ ] 🟡 Elegir proveedor: Twilio, AWS SNS, Infobip o uno colombiano (Hablame, Masivapp), que suelen ser más baratos y entregan mejor a operadores locales.
- [ ] 🟡 ¿Quién asume el costo de los SMS? En el modelo multi-tenant, ¿cada entidad paga los suyos?
- [ ] ⚪ Alternativa futura: código por WhatsApp (requiere Business API, que por ahora se descartó).

### `bootstrap-platform-admin` 🔴
Decisión: script SQL que deja la cuenta `ADMIN` con una clave inutilizable; el propio admin fija su clave con el flujo de recuperación (el operador le entrega el código del log). Incluye recuperación de emergencia documentada y protección contra perder el acceso administrativo. Depende de `add-password-recovery-ui`.
Implementado: script `ops/sql/bootstrap-admin.sql` (modos `create`, `promote`, `recover`, `block`; vista previa por defecto) y procedimiento en [ops-admin-recovery.md](ops-admin-recovery.md). El script no contiene datos ni credenciales.
- [x] 🟡 Reglas de protección implementadas tal como se propusieron: un `MODERATOR` no suspende a un `ADMIN`, nadie suspende al último `ADMIN` activo y las sanciones automáticas no se aplican a `ADMIN`. Revisarlas si cambia el criterio.
- [ ] 🟡 ¿Quién será el operador técnico (con acceso a la base de datos) en cada despliegue?
- [ ] ⚪ ¿El administrador de una entidad podrá crear a otros administradores desde la UI? Recomendación: sí, dentro de su entidad.
- [ ] ⚪ Otros changes deben respetar la protección: `add-automatic-temporary-suspension` (excluir `ADMIN`) y `add-admin-moderation-history-ui` (mostrar actores que no son un id, como `SYSTEM_BOOTSTRAP`).

### `add-password-recovery-ui` 🔴 (entra al MVP)
Sin pendientes. Es la vía con la que el primer administrador fija su clave (`bootstrap-platform-admin`). En el piloto cerrado funciona con el canal provisional por log: el operador entrega el código. Con `add-sms-verification-provider` los códigos llegan solos.

### `adopt-database-migrations` ✅
Implementado: Flyway con `V1__baseline.sql`, `ddl-auto=validate` y `SchemaMigrationTest`. Los changes que migran datos agregan `V2+` siguiendo [docs/database-migrations.md](database-migrations.md).

### `support-per-entity-deployment` (multi-entidad) 🟡
**Decisiones confirmadas:**
- Un *tenant* es una entidad pública (alcaldía, municipio, SENA u otra) que opera la bolsa de trabajo de su territorio.
- **Opción A: una instancia por entidad.** Cada entidad tiene su propio frontend, backend y base de datos; se despliega la misma imagen con distinta configuración.
- Cuentas independientes por entidad: una persona puede registrarse en dos entidades y cada entidad verifica a sus usuarios. Sin identidad global; solo tendría sentido a escala estatal.
- Ofertas, moderación, categorías y umbrales son propios de cada entidad.
- Sin visibilidad regional: dependería de acuerdos entre entidades.
- La separación de bases encaja con la Ley 1581 de 2012: cada entidad es responsable del tratamiento de los datos de sus usuarios.

**Pendientes:**
- [ ] ⚪ ¿La marca (logo, colores) se define por variables de entorno o la administra la entidad desde la UI? Recomendación: variables de entorno en el MVP.
- [ ] 🟡 Términos y condiciones y política de tratamiento de datos propios de cada entidad: ¿texto configurable por instancia o un documento por entidad enlazado desde la app?
- [ ] ⚪ Automatizar el despliegue de versiones en todas las entidades cuando sean varias (ej. pipeline que publique la imagen con un tag y cada instancia la actualice).
- [ ] ⚪ Fuera de alcance por ahora: runtime compartido con una base por entidad (opción B), catálogo central de entidades y panel de operador multi-entidad.

### Visión del producto
- [ ] ⚪ La motivación (reemplazar los grupos de Facebook) ya está en las secciones 1 y 2 del MVP. Conviene agregar al documento la visión multi-entidad: la plataforma la operan entidades públicas para su territorio.

---

## 2. Pendientes por change

### `add-whatsapp-contact`
- [ ] ⚪ ¿El correo empresarial se define en cada oferta o una sola vez en una **página o perfil público de empresa**? Hoy esa página no existe; crearla sería otro change. Recomendación: campo en el perfil de la empresa, reutilizado por todas sus ofertas.

### `add-service-offer-contact`
- [x] Límite diario de contactos revelados por usuario (anti-scraping): hasta 30 ofertas de servicio distintas por cuenta en una ventana móvil de 24 horas, configurable con `APP_CONTACT_REVEAL_DAILY_LIMIT`; repetir una oferta ya revelada no consume cupo.

### `limit-review-to-new-publishers`
- [ ] ⚪ ¿Un usuario que sale de una suspensión vuelve a requerir revisión previa? Recomendación: sí, durante sus siguientes 3 publicaciones.

### `clarify-publisher-eligibility`
- [x] Comerciantes sin NIT: se acepta su RUT como NIT; el número y el dígito de verificación se separan en `split-tax-id-check-digit`.
- [x] Ofertas `JOB` existentes de autores sin `EMPLOYER`: no hay ofertas reales, se despliega desde cero; sin transición.
- [x] Efecto de revocar la verificación: se mueve al change futuro `add-company-verification-revocation`.

### `split-tax-id-check-digit`
- [ ] ⚪ ¿Se valida el DV con el algoritmo de la DIAN? Recomendación: solo formato en el MVP.

### `add-company-verification-revocation`
- [x] Si se revoca la verificación, sus ofertas `JOB` activas pasan a `INACTIVE` con aviso al autor y se recuperan editándolas tras reverificarse.
- [x] La cuenta revocada puede volver a solicitar la verificación con la misma fila.
- [x] Revocan moderadores y administradores, igual que aprobar y rechazar.
- [ ] 🟡 Aprobar una oferta `JOB` de una cuenta sin el rol `EMPLOYER` (por ejemplo, una oferta en `PENDING_REVIEW` de una empresa revocada) debería rechazarse.
- [ ] 🟡 `add-offer-lifecycle-expiration` (#32) debe incluir las ofertas `INACTIVE` por revocación de la verificación (restaurar al reverificarse y cerrar al pasar el plazo).

### `fix-offer-apply-eligibility`
- [x] Una cuenta de empresa no se postula a ninguna oferta (`403 EMPLOYER_CANNOT_APPLY`, leído de la cuenta) y no ve «Mis postulaciones» en la interfaz.
- [ ] 🟡 ¿Poder volver a postularse tras retirar una postulación? Hoy el servidor rechaza el duplicado en cualquier estado (restricción única) y ninguna pantalla permite retirar; permitirlo sería un cambio de producto y de restricción.
- [ ] 🟡 Rechazar en el servidor las postulaciones a ofertas `SERVICE`: hoy la API las acepta y solo la interfaz deja de ofrecerlas.

### `add-role-based-navigation`
- [x] La cabecera ofrece los enlaces según el perfil (persona común, empresa, personal de moderación) con una sola consulta de roles (`AccountRolesService`).
- [ ] 🟡 Unificar la navegación de las pantallas administrativas: hoy cada una repite su propia cabecera y no usa los perfiles de navegación.
- [ ] 🟡 Que `ReporterAccountService` reutilice `AccountRolesService` en lugar de consultar `GET /me` por su cuenta (hoy hay una consulta por cada servicio).

### `add-action-dialogs`
- [x] Modal para pedir y confirmar una acción sobre un registro y toast para informar el resultado; servicio con configuración y `<dialog>` nativo, sin dependencias.
- [ ] 🟡 Migrar el resto de pantallas y de mensajes de resultado al patrón: `unify-action-feedback` (#41).
- [ ] ⚪ Animaciones de entrada y salida del diálogo y del toast: `add-ui-transitions` (#31).
- [ ] ⚪ ¿Mostrar con toast los errores inesperados de cualquier petición (red caída, 500) desde el interceptor? Hoy cada pantalla decide cómo muestra un fallo de carga.

### `show-address-to-verified-users`
- [ ] ⚪ ¿La referencia general (barrio/sector) de personas es pública o solo para usuarios verificados? Recomendación: pública, porque ya no es un dato sensible.
- [ ] ⚪ ¿La dirección de la empresa es visible también para visitantes anónimos? Recomendación: sí, es información pública.
- [ ] ⚪ ¿Validar de forma heurística que la referencia no sea una dirección exacta (rechazar patrones como "Calle 10 # 5-23")?

### `add-automatic-temporary-suspension` (escalera: aviso → 7 días → 30 días → permanente)
- [ ] 🟡 Valor de K: cuántos reportantes únicos forman un disparo. Recomendación inicial: 3.
- [ ] 🟡 ¿Cuentan los reportes abiertos o solo los validados por un moderador? Contar abiertos permite que un grupo coordinado sancione a alguien. Recomendación: abiertos para el aviso, validados para las suspensiones.
- [ ] ⚪ ¿El nivel de sanción caduca (ej. baja un escalón tras 6 meses sin reportes)?
- [ ] ⚪ ¿Las sanciones manuales de un moderador avanzan el nivel? Recomendación: sí.

### `add-report-ui`
- [x] ⚪ ¿Dónde se reporta a un usuario si los perfiles no son públicos? Desde la oferta (al autor) y desde la postulación (al postulante), con `authorId` y `applicantId`; la oferta también desde Mis postulaciones.
- [ ] 🟡 `authorId` queda visible para los visitantes en la oferta pública (no revela contacto). Revisarlo junto con la fuga de `authorPhone` y `phone` en las respuestas administrativas (ver `split-report-categories`).
- [ ] ⚪ El detalle de la oferta consulta `GET /me` dos veces (el enlace «Moderar» y las acciones de reportar). Unificarlas con `ReporterAccountService`.
- [ ] ⚪ El mensaje de éxito de un reporte promete un aviso cuando se resuelva: ese aviso (`REPORT`) debe verse en `add-moderation-notices-ui`.

### `route-reported-offers-to-review`
- [x] ⚪ Valor inicial del umbral: 3 por defecto, configurable con `APP_MODERATION_OFFER_REPORT_THRESHOLD`; el documento de producto ya lo dice.
- [x] ⚪ Al decidir sobre una oferta, sus reportes abiertos se resuelven todos (cascada siempre, también al resolver un reporte con acción): rechazar u ocultar los da por válidos, aprobar o restaurar los descarta y cerrar los descarta con su propio motivo.
- [ ] ⚪ `GET /admin/reports` no se filtra por oferta: el enlace «Ver reportes» de la tarjeta abre la lista completa. Filtrar por oferta exige un parámetro opcional (regla de nulos de PostgreSQL).
- [ ] ⚪ Si el autor cierra su propia oferta (`POST /offers/{id}/close`), sus reportes abiertos no se descartan solos: un moderador los descarta.
- [ ] ⚪ Tras aprobar una oferta reportada, los reportes se descartan y esas personas pueden reportar otra vez; con el umbral en 3 puede repetirse el ciclo de revisión. Vigilar en el historial.
- [ ] ⚪ `add-moderation-notices-ui` y `add-admin-moderation-history-ui` deben rotular la acción `SENT_TO_REVIEW` (actor `SYSTEM`); `add-automatic-temporary-suspension` cuenta ahora también los `RESOLVED` que salen de la cascada.

### `add-user-warnings`
- [x] ⚪ Una advertencia es solo el evento: acción `WARN`, aviso, historial y conteo; las advertencias salen del historial, sin columna ni migración.
- [x] ⚪ ¿El usuario debe confirmar que leyó la advertencia? Decidido que no: no se bloquea nada; el aviso ya guarda `readAt`.
- [ ] 🟡 ¿Una advertencia manual cuenta como un escalón de la escalera? Es de `add-automatic-temporary-suspension` (#17), que define el nivel de sanción. Recomendación: sí.
- [ ] ⚪ Advertir también al resolver un reporte de usuario (una acción `WARN` junto a `SUSPEND` en el panel de reportes). Hoy solo se advierte desde «Cuentas».
- [ ] ⚪ Un índice del historial por tipo y objetivo para contar advertencias sin recorrerlo; lo trae `add-admin-moderation-history-ui` (#18) cuando filtre por tipo de objetivo.

### `add-admin-metrics`
- [ ] ⚪ Lista definitiva de métricas (propuesta en el proposal).
- [ ] ⚪ ¿Versión pública de métricas (ej. "categorías con más demanda") en el dashboard público?
- [ ] ⚪ ¿Exportar a CSV?

### `add-sensitive-word-review`
- [ ] 🟡 Lista inicial de términos sensibles (borrador: "inversión inicial", "pago por inscripción", "multinivel", "contenido adulto"...).
- [ ] ⚪ ¿Administrar desde la UI o desde configuración? Recomendación: UI.
- [ ] ⚪ ¿La categoría "otros" va siempre a revisión o solo cuando hay coincidencia?

### `show-author-verification-on-offers`
- [ ] ⚪ ¿Mostrar el nombre de la empresa (`companyName`) en lugar del nombre de la persona? Recomendación: sí.

### `add-public-and-user-dashboards`
- [x] ⚪ Contenido del dashboard público además del buscador y las ofertas recientes: categorías y llamados a la acción, sin métricas (las públicas siguen pendientes en `add-admin-metrics`).
- [x] ⚪ ¿Se conserva la guía de diseño en producción? No: solo en desarrollo (`/design-guide`).

### `split-report-categories`
- [x] ⚪ ¿Se conservan `ILLEGAL` y `PRIVACY` como categorías adicionales? Sí, cubren el contenido prohibido de la sección 8C (`ILLEGAL` solo en ofertas, `PRIVACY` en ofertas y usuarios).
- [x] ⚪ Contexto del reporte para el moderador: resumen del objetivo, enlace a la oferta, contacto del titular (no del reportante) con registro de quién contactó a quién y cuándo, y resolver con acción en un solo paso, solo sobre el reporte elegido. Decidido en este change.
- [ ] 🟡 Cerrar la fuga del teléfono: `GET /admin/offers` devuelve `authorPhone` y `GET /admin/accounts` devuelve `phone` a cualquier moderador, así que el registro de contactos solo cubre los hechos desde un reporte. Mejora posterior: quitarlos de ambas respuestas para que `GET /admin/reports/{id}/contact` sea la única vía.
- [x] ⚪ «Resolver también los demás reportes del mismo objetivo»: cumplido para las ofertas por `route-reported-offers-to-review` (cascada al decidir sobre la oferta). Para reportes de cuentas sigue resolviéndose solo el reporte elegido.

### `add-appeal-ui`
- [ ] 🟡 ¿Cómo apela alguien suspendido que no puede iniciar sesión? Propuesta: página pública con verificación por código SMS (depende del proveedor de SMS).
- [ ] ⚪ ¿Evidencia solo en texto o también archivos? Recomendación: solo texto en el MVP. Los archivos requieren almacenamiento externo (`STORAGE_*`).

### `add-moderation-notices-ui`
- [ ] ⚪ Pospuesto a `add-appeal-ui` (#25): una cuenta suspendida no ve sus avisos. ¿Mostrar el motivo en la respuesta de login rechazado o avisar por SMS? Recomendación: en la respuesta de login.

### `add-profile-search-ui`
- [ ] 🟡 ¿Solo las empresas verificadas pueden buscar trabajadores? Recomendación: sí.
- [ ] 🟡 ¿Una empresa puede contactar por WhatsApp a un trabajador encontrado sin que este se haya postulado?
- [ ] ⚪ Filtros adicionales (categoría, disponibilidad).

### `add-offer-close-ui`
- [x] Al cerrar una oferta (autor o moderador), sus postulaciones `SUBMITTED` e `IN_REVIEW` pasan al estado nuevo `CLOSED` («Oferta cerrada»); las `ACCEPTED`, `REJECTED` y `WITHDRAWN` no cambian. El aviso al postulante es el estado visible en «Mis postulaciones».
- [x] Cerrar una oferta `INACTIVE`: no se hace a mano; pasa al change `add-offer-lifecycle-expiration`.
- [x] La empresa puede seguir consultando el contacto de una postulación `CLOSED` (`GET /applications/{id}/contact` no cambia).

### `add-offer-lifecycle-expiration`
- [x] Al suspender o desactivar al autor, sus ofertas `ACTIVE` pasan a `INACTIVE`; se restauran si vuelve antes de 30 días y si no se cierran solas (plazo configurable). Un ban permanente las cierra de inmediato.
- [x] Un ban permanente es una suspensión sin fecha de fin; una suspensión con fecha es temporal.
- [x] Una oferta `HIDDEN` de un autor que se suspende conserva `HIDDEN` al restaurar: solo se tocan las `ACTIVE`.
- [x] Una cuenta desactivada que se reactiva restaura sus ofertas igual que tras una suspensión, dentro del plazo.

### `add-admin-company-verification-ui`
- [ ] ⚪ ¿Cómo valida el moderador el NIT? Recomendación: consulta manual en el RUES en el MVP.

### `add-admin-moderation-history-ui`
- [ ] ⚪ ¿El historial es visible para `MODERATOR` o solo para `ADMIN`?

### `add-temporary-suspension-ui`
- [ ] ⚪ ¿Duraciones predefinidas o fecha libre? Recomendación: predefinidas, alineadas con la escalera (7 y 30 días).

---

## 3. Antes de empezar los changes

- [ ] Completar y archivar `initial-project-setup` (tareas 8.1–8.3) para que sus specs pasen a `openspec/specs/` y los nuevos changes puedan escribir deltas sobre ellas.
- [ ] Actualizar `docs/MVP Portal de trabajo Pto Asis.md` con las decisiones tomadas (revisión desde 3 aprobadas, escalera de sanciones, umbral de reportes, quién publica `JOB`, dirección como referencia general).
