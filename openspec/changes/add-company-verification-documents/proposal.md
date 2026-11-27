# Proposal

> **Alcance a futuro.** Este change es solo `proposal.md`: fija la intención y deja decisiones pendientes con recomendación. No tiene specs, diseño ni tareas. Se desarrolla con `/opsx:propose add-company-verification-documents` cuando llegue su turno.

## Why

Hoy el moderador decide una verificación de empresa con lo que la persona escribe: razón social, NIT o RUT y dígito de verificación. La decisión del MVP fue que el moderador consulte ese NIT en el RUES por su cuenta, **sin adjuntos** (`docs/orden-de-implementacion.md`, fila #4). Eso alcanza para un piloto cerrado donde moderación conoce a las empresas, pero no para abrir la plataforma al público (hito C): el moderador no puede comprobar que quien solicita es realmente quien representa a la empresa, ni conserva evidencia de por qué la verificó.

Verificar una empresa le da el rol `EMPLOYER` y, con él, publicar empleos y ver los teléfonos de los postulantes; y desde `add-company-verification-revocation` también puede revocarse. Una decisión con consecuencias así debe poder apoyarse en un soporte documental: el registro o certificado de la Cámara de Comercio, el RUT u otro documento equivalente.

## What Changes

- **La solicitud de verificación puede llevar documentos en PDF.** La persona adjunta, junto con el NIT o RUT, uno o más PDF que respaldan a la empresa. Cada documento declara su tipo: certificado de existencia y representación legal o registro mercantil de la Cámara de Comercio, copia del RUT, u otro.
- **Exigirlos es una configuración, no un cambio de código:** `OFF` (no se piden), `OPTIONAL` (se pueden adjuntar) o `REQUIRED` (sin al menos un documento no se envía la solicitud). La recomendación es `OPTIONAL` en el piloto y `REQUIRED` al abrir al público, y que cada entidad lo decida para su instancia (ver `support-per-entity-deployment`).
- **Solo PDF, con límites:** se valida el contenido (no solo la extensión ni el tipo que declara el navegador), con un tamaño máximo por archivo y un máximo de archivos por solicitud, ambos configurables.
- **El moderador abre los documentos desde la pantalla de verificación de empresas:** cada solicitud lista los documentos adjuntos (tipo, nombre y tamaño) y ofrece «Ver documento». El acceso es solo para `ADMIN` y `MODERATOR`.
- **Cada documento abierto queda en el historial de moderación** (acción `DOCUMENT_OPENED`, con quién y cuándo), igual que ya ocurre con la apertura del contacto de un reporte (`CONTACT_OPENED`).
- **Los documentos nunca salen por una ruta pública ni por la cuenta de otra persona:** ni en respuestas de ofertas, ni en el listado de cuentas, ni en el token. La persona solicitante ve los metadatos de lo que envió, no el contenido de otras.
- **La pantalla de la empresa** (`/company-verification`) gana la selección de documentos con su tipo, sus errores junto al campo y el estado «documentos recibidos» una vez enviada la solicitud.

### Endpoints previstos (cumplen el contrato de la API, salvo la descarga: ver «Estándares»)

| Método y ruta | Cambio | Resultado |
|---|---|---|
| `POST /me/company-verification` | Acepta además `multipart/form-data` (una parte JSON con los datos de siempre y las partes de PDF) | `201` con la solicitud, ahora con `documents` (metadatos) |
| `GET /me/company-verification` | La solicitud trae `documents` (metadatos, sin contenido) | `200`, como hasta ahora |
| `GET /admin/company-verifications/pending` y `GET /admin/company-verifications?status=` | Cada solicitud trae `documents` (metadatos) | `200`, como hasta ahora |
| `GET /admin/company-verifications/{id}/documents/{documentId}` | Nuevo: descarga un PDF y registra `DOCUMENT_OPENED` | `200` con el PDF, solo moderación |

Errores previstos (los códigos y estados se fijan en el diseño): documento que no es PDF, documento demasiado grande, demasiados documentos, documentos obligatorios ausentes (`400`), documento inexistente (`404`). Los demás reutilizan el catálogo (`401`, `403`, `404 VERIFICATION_REQUEST_NOT_FOUND`). Una carga que excede el límite del servidor debe responder `400` con su `code`, nunca `500`.

### Estándares que aplican, definen o modifican

- **Contrato de la API (`api-contract`) — este change lo modifica.** Hoy toda respuesta es el sobre `ApiResponse<T>` y `EnvelopeCoverageTest` rompe el build si un endpoint devuelve otra forma. Una descarga de PDF es una respuesta binaria. Se propone una **excepción acotada a esa sola ruta**: el éxito es el PDF (`Content-Type: application/pdf`) y todo error sigue siendo el sobre con su `code`. Alternativa: devolver el PDF en base64 dentro de `data`, que no rompe el contrato pero encarece cada descarga (alrededor de un tercio) y complica el frontend. Se documenta la excepción en el spec `api-contract` y en `docs/api.md`.
- **Manejo de archivos — patrón nuevo que este change define.** El proyecto no maneja archivos hoy. Se documenta como estándar (en `docs/api.md` y en el spec que corresponda): validar el contenido, límites, nombre saneado, descarga siempre como adjunto con `X-Content-Type-Options: nosniff`, nunca en línea desde el origen de la aplicación.
- **Migraciones versionadas** (`docs/database-migrations.md`): una migración para los documentos y una restricción de tipos.
- **`docs/frontend_conventions.md`:** `finalize()` en cada llamada (punto 12), errores junto al campo y al botón de envío (punto 13), estados de carga con texto contextual (punto 11) en la carga y en la descarga.
- **Protección de datos personales:** los documentos de una empresa contienen datos personales (por ejemplo, el representante legal). Aplica la normativa de protección de datos del proyecto (la Ley 1581 de 2012 ya está referida en `docs/TODO.md`): finalidad declarada en el formulario, acceso restringido y una regla de retención. Ver las decisiones pendientes.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `user-auth`: la solicitud de verificación admite documentos PDF (opcionales u obligatorios según la configuración), la pantalla de la empresa y la de moderación.
- `moderation`: el registro en el historial de la apertura de un documento.
- `api-contract`: la excepción acotada para la descarga binaria y las reglas del manejo de archivos (si se confirma esa alternativa en el diseño).

## Impact

- Backend: `CompanyVerification` y su servicio de solicitud, una entidad, repositorio y servicio de documentos, un controlador de descarga, propiedades de configuración (modo, tamaño y cantidad), el registro `DOCUMENT_OPENED` en `moderation_actions`, la excepción en `EnvelopeCoverageTest`, el manejo de la carga excedida y una migración.
- Frontend: `auth-api.service.ts` (tipos de la solicitud con `documents`), `AdminApiService` (descarga autenticada: el navegador no puede abrir un enlace con el `Authorization` de la sesión, así que la descarga se pide por `HttpClient` y se entrega como archivo), `company-verification-page`, `admin-company-verifications-page` y el rótulo `DOCUMENT_OPENED` del historial (`add-admin-moderation-history-ui`).
- Infraestructura: el Nginx del frontend (`frontend/nginx.conf`) y Spring no tienen hoy límites de carga configurados y los valores por defecto (1 MB) son menores que un PDF común: hay que fijar `client_max_body_size` y `spring.servlet.multipart.*` coherentes con el máximo elegido. Documentarlo en `docs/deploy-render.md`.
- Documentación y scripts: `docs/api.md`, `docs/deploy-render.md`, `docs/dev-test-users.md` (cuentas de prueba con documentos) y `scripts/e2e-api.ps1` (PowerShell 5.1 no arma `multipart/form-data` por sí solo: el script construye el cuerpo a mano con un PDF mínimo).
- Relaciones: depende de #4, #5 y `add-company-verification-revocation` (todos archivados; reutiliza la misma fila de solicitud y el reenvío tras rechazo o revocación). Conviene antes de la Ola 6 (abrir al público) y se coordina con `support-per-entity-deployment` (modo por entidad y almacenamiento) y con `add-admin-moderation-history-ui` (rótulo `DOCUMENT_OPENED`).
- Frontend de moderación: aprobar, rechazar y revocar con motivo usan el diálogo y el toast compartidos (`ActionDialogService`, `add-action-dialogs` #40, archivado). «Ver documento» es una descarga y no pasa por el diálogo.

## Configuración para producción

| Variable | Valor inicial recomendado | Uso |
|---|---|---|
| `APP_COMPANY_VERIFICATION_DOCUMENTS` | `OPTIONAL` | `OFF`, `OPTIONAL` o `REQUIRED` |
| `APP_COMPANY_VERIFICATION_DOCUMENT_MAX_BYTES` | 5 MB | Tamaño máximo de cada PDF |
| `APP_COMPANY_VERIFICATION_DOCUMENT_MAX_COUNT` | 3 | Máximo de documentos por solicitud |

Los nombres definitivos se fijan en el diseño. Además hay que alinear el límite de Nginx y de Spring con el máximo por solicitud, y confirmar el espacio de la base de datos del plan elegido en Render.

## Fuera de alcance

- **Verificar automáticamente el contenido de los documentos** (lectura del PDF, cruce con el RUES o con la Cámara de Comercio): la decisión sigue siendo del moderador.
- **Escaneo de virus.** Se mitiga con validar que sea un PDF, descargar siempre como adjunto y no abrirlo en línea. Si se opera con documentos de terceros a escala, es un change aparte.
- **Otros formatos** (imágenes, Word) y **documentos de identidad de personas.**
- **Documentos para otros trámites** (apelaciones, evidencia de reportes): el patrón de archivos que se defina aquí podrá reutilizarse, pero no se implementa para ellos.

## Decisiones pendientes

Ninguna está resuelta con quien decide el producto; cada una lleva la recomendación con la que se partiría.

1. **Modo por defecto.** Recomendación: `OPTIONAL` en el piloto y `REQUIRED` al abrir al público, configurable por instancia.
2. **Dónde se guardan los PDF.** Opciones: PostgreSQL (`bytea`), disco persistente del servicio o almacenamiento de objetos externo. Render no ofrece disco persistente en el plan y el servicio que se usa hoy no lo garantiza, y un almacenamiento externo agrega una dependencia y credenciales. Recomendación: **PostgreSQL** para el piloto, con los límites de 5 MB por archivo y 3 por solicitud: sin infraestructura nueva, transaccional con la solicitud y cubierto por los respaldos de la base. Se reconsidera si el volumen crece.
3. **Cómo se envían.** Una sola petición `multipart/form-data` que crea la solicitud y sus documentos de forma atómica, o subir los documentos después de crear la solicitud. Recomendación: **una sola petición atómica**, que valida en un solo lugar si faltan documentos con `REQUIRED`; corregir un documento equivocado se hace como hoy, con rechazo y reenvío, sin editar documentos mientras la solicitud está en revisión. Sin documentos, el formato JSON actual sigue siendo válido cuando el modo no los exige.
4. **Descarga binaria o base64.** Ver «Estándares». Recomendación: descarga binaria con la excepción acotada en el contrato.
5. **Retención.** Qué pasa con los documentos al reenviar, rechazar, verificar o revocar. Recomendación: reemplazar los anteriores al reenviar, conservarlos mientras la verificación esté vigente (sostienen la decisión y su revocación) y borrarlos pasado un plazo configurable tras un rechazo. La regla definitiva y el texto de tratamiento de datos del formulario los confirma quien opera la plataforma.
6. **Qué documentos se piden.** Recomendación de partida: certificado de la Cámara de Comercio y copia del RUT, más «otro»; no pedir la cédula del representante legal para no recoger datos personales que no hacen falta (minimización).
7. **Qué ve la persona solicitante.** Recomendación: los metadatos de lo que envió (tipo, nombre, tamaño), sin poder volver a descargar el contenido.
