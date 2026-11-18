# Design

## Context

Ver `proposal.md` (motivo, decisiones asumidas) y `specs/job-seeker-profiles/spec.md` (requisitos).

Estado actual, observado en el código:
- `JobSeekerProfile` guarda `skills`, `experience` y `bio` como texto libre; no hay datos estructurados que filtrar.
- `JobSeekerProfileRepository.searchAvailable(text, pageable)` es una consulta JPQL con `lower(... like ...)`; el texto ausente se normaliza a `''`. El orden lo pone `PageRequests.resolve` (`updatedAt` y `id`).
- El esquema lo gestiona Flyway (`V1__baseline.sql`; `ddl-auto=validate`); los enums persistidos llevan `CHECK` (ver `docs/database-migrations.md`).
- Un valor de enumeración desconocido en un cuerpo JSON produce 400 `MALFORMED_REQUEST`; en un parámetro de consulta, 400 `INVALID_PARAMETER` (`GlobalExceptionHandler`).
- El frontend traduce enums a texto en español en el propio cliente (`OfferType`), y no tiene un selector múltiple en `shared/ui` (hay button, card, badge, request-state).
- Depende de `add-profile-search-ui`, que crea `profiles-api.service.ts` y la página `profile-search`.

## Goals / Non-Goals

**Goals**
- Dos filtros por etiqueta estructurada, de selección múltiple, sobre la búsqueda existente.
- Que todo perfil que se guarde desde ahora tenga al menos un tipo de habilidad, y que los perfiles actuales sigan funcionando hasta que su titular los complete.

**Non-Goals**
- Catálogo administrable de habilidades, deducir etiquetas del texto libre, filtros por municipio o disponibilidad, hacer obligatorio el rango de experiencia, o rellenar los perfiles existentes con una etiqueta que la persona no declaró.

## Decisions

### 1. Enumeraciones cerradas del backend, con texto en el frontend
Dos enums en `profiles/domain`: `ExperienceRange` (`UNDER_1`, `ONE_TO_THREE`, `THREE_TO_FIVE`, `OVER_FIVE`) y `SkillType` (12 valores, ver spec; `NONE` es «Sin habilidades destacadas»). El frontend define las listas de opciones con su texto en español en `core/profiles/profile-labels.ts`, una sola fuente para el selector, la tarjeta y la edición.
- Alternativa descartada: tabla de catálogo como `offer_categories`. Permitiría cambiar las opciones sin desplegar, pero añade CRUD de administración, un endpoint paginado de opciones y una carga más por pantalla, para una lista que cambia poco.
- Alternativa descartada: endpoint `GET /profiles/filters` con las opciones. Sería una colección y tendría que paginarse (contrato), y duplicaría lo que el frontend ya hace con `OfferType`.
- Riesgo asumido: añadir un valor exige cambiar backend (enum, restricción) y frontend a la vez; se documenta en `docs/api.md`.

### 2. Modelo de datos
- `job_seeker_profiles.experience_range` `varchar(16)` nullable, con `CHECK` de los cuatro valores, mapeada con `@Enumerated(STRING)`.
- Tabla `job_seeker_profile_skill_types (profile_id bigint FK, skill_type varchar(32))`, clave primaria compuesta, `CHECK` de los doce valores e índice por `skill_type`; mapeada con `@ElementCollection` de `Set<SkillType>` con `@BatchSize(50)`.
- Migración `V2__add_profile_search_labels.sql` en el mismo commit que la entidad; los perfiles existentes quedan con `NULL` y sin filas. Sin migración de datos: no se les asigna `NONE`, porque sería declarar por la persona que no tiene habilidades.
- La obligatoriedad del tipo se aplica en la API y no en la base de datos: la tabla no puede exigir «al menos una fila» sin un disparador, y los perfiles anteriores deben poder existir sin filas hasta su próximo guardado.
- Alternativa descartada: una columna de texto con lista separada por comas, o una máscara de bits: impiden el índice y `CHECK`, y son frágiles.
- Alternativa descartada: un solo tipo de habilidad por perfil. Una persona con oficios mixtos («cocina» y «servicio al cliente») quedaría mal representada; el tope de tres evita etiquetar todo.

### 3. Consulta con filtros opcionales sin nulos sin tipo
`searchAvailable` pasa a recibir `text`, `filterRanges`, `ranges`, `filterSkills` y `skills`:

```
... and (:filterRanges = false or p.experienceRange in :ranges)
    and (:filterSkills = false or exists (select 1 from p.skillTypes t where t in :skills))
```

- El servicio nunca pasa `null`: manda un booleano que indica si el filtro está activo y una lista que, cuando está vacía, se sustituye por un único valor del enum como marcador (no se evalúa porque el booleano es `false`). Así no hay parámetros nulos sin tipo ni `IN ()` vacío en PostgreSQL, que es el fallo que las reglas del proyecto piden evitar.
- Se usa `exists` y no `join`, para que un perfil con varios tipos coincidentes cuente y aparezca una sola vez, y para que la consulta de conteo del `Page` siga correcta.
- Se pagina en la base de datos; orden por defecto `updatedAt` descendente con `id` de desempate y lista blanca de sort `updatedAt`, sin cambios.
- Los tipos se cargan para el mapeo con `@BatchSize`, para no hacer una consulta por perfil en cada página de 12.

### 4. Contrato de la API
- `GET /api/profiles`: `ApiResponse<PageResponse<PublicJobSeekerProfileResponse>>`. Parámetros `experienceRanges` y `skillTypes` como `List<Enum>` (Spring acepta valores separados por coma o parámetros repetidos; un valor vacío equivale a ausente). Valor desconocido: 400 `INVALID_PARAMETER` por el manejador existente. Sin sesión: 401 `UNAUTHENTICATED`. No hay 403 ni 404 (no hay rol ni id) ni 409.
- `PublicJobSeekerProfileResponse` agrega `experienceRange` y `skillTypes`; `JobSeekerProfileResponse` también. Un recurso, un DTO, igual al guardar y al consultar.
- `SaveJobSeekerProfileRequest` agrega `experienceRange` (nullable) y `skillTypes` (`Set<SkillType>`, `@NotEmpty` y `@Size(max = 3)`, sin valor por defecto). El set colapsa repetidos. Un valor fuera de la lista da 400 `MALFORMED_REQUEST` (comportamiento existente); `skillTypes` ausente, nulo o vacío, con más de tres, o con `NONE` junto a otro tipo, da 400 `VALIDATION_FAILED` con `details` en `skillTypes`.
- La exclusividad de `NONE` se valida con una restricción de Bean Validation sobre el propio request (por ejemplo `@AssertTrue` o una anotación propia), de modo que el error llegue por el mismo manejador y con `field` `skillTypes`; no se crea una vía de error nueva.
- **Cambio de contrato (declarado):** `PUT /profiles/me` deja de aceptar un cuerpo sin `skillTypes`. Es un endpoint modificado, no un patrón nuevo; el contrato general (`api-contract`) no cambia, solo la validación de este recurso. El único cliente es la pantalla de perfil, que se actualiza aquí; `scripts/e2e-api.ps1` no usa `/profiles`.
- No se crean `ErrorCode`. `PUT /profiles/me` sigue respondiendo 200 con el perfil (acción sobre un recurso existente).
- `docs/api.md`: parámetros, valores válidos y la nota de que las etiquetas faltantes excluyen al perfil de la búsqueda filtrada.

### 5. Frontend
- **Componente compartido** `shared/ui/multi-select/` (`.ts`, `.html`, `.css`): botón que abre un panel de casillas con `aria-expanded`, `aria-haspopup`, etiqueta visible y texto de resumen («Todos», «2 seleccionados»); inputs `label`, `options: {value,label}[]`, `selected`, `max?`, `exclusiveValue?`, `disabled`; salida `selectedChange`. Con `exclusiveValue`, marcar ese valor desmarca los demás y marcar cualquier otro lo desmarca; la edición del perfil lo usa con `NONE`. Se cierra con Escape y al hacer clic fuera, y se opera con teclado. Se reutiliza en la búsqueda y en la edición del perfil (con `max` 3).
  - Alternativa descartada: `<select multiple>` nativo: exige Ctrl+clic, es poco accesible en móvil y no muestra cuántos hay marcados.
- **Búsqueda** (`profile-search-page`): dos `app-multi-select` separados, botón «Limpiar filtros» que aparece con algún filtro activo; cada cambio llama `search(0)`; el estado de filtros vive en el componente y se envía en cada petición (cambio de página, orden y texto lo conservan). Tarjeta: etiquetas con `app-badge`. Mensaje de vacío distinto cuando hay filtros.
- **Servicio**: `ProfilesApiService.search` agrega `experienceRanges` y `skillTypes` (arreglos) y los envía como un solo parámetro con valores separados por coma, solo si no están vacíos.
- **Perfil propio** (`job-seeker-profile-page`): un `<select>` simple de rango (con opción vacía) y el `app-multi-select` de tipos con `max` 3 y `exclusiveValue` `NONE`; el formulario no se puede enviar sin al menos un tipo (validador en el formulario) y muestra el motivo; los valores van en el `PUT`. Un perfil anterior sin tipos abre con el selector vacío y un aviso. En la búsqueda, el filtro usa la misma lista de doce, sin `exclusiveValue` (marcar varios es válido para buscar).

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Contrato de la API | `ApiResponse<PageResponse<...>>`, colección paginada en base de datos, orden por defecto con `id`, errores con `code` estable (`INVALID_PARAMETER`, `MALFORMED_REQUEST`, `VALIDATION_FAILED`, `UNAUTHENTICATED`), sin `ErrorCode` nuevos |
| Parámetros opcionales en PostgreSQL | Booleano de filtro activo más lista no vacía; sin nulos sin tipo; `ProfileSearchIntegrationTest` los cubre ausentes, vacíos y presentes |
| Migraciones (`docs/database-migrations.md`) | `V2` con `CHECK` de enums en el mismo commit que la entidad; `SchemaMigrationTest` |
| Privacidad | Solo se agregan etiquetas; sin teléfono, documento, dirección ni id; nombre recortado intacto |
| `docs/frontend_conventions.md` | Componente nuevo en carpeta propia con archivos separados; estados de carga conservados; reutiliza `app-badge`, `app-button`, `app-card` |
| Lógica de negocio con prueba | Servicio, consulta, DTO/validación (obligatoriedad, máximo de tres y exclusividad de `NONE`) y componente con sus pruebas |
| Frontend lee el sobre solo en `ApiHttpService` | Sin cambios; el servicio sigue usando `get`/`put` |

Sin desviaciones.

## Risks / Trade-offs

- [Perfiles existentes sin etiquetas desaparecen al filtrar] → Aceptado y comunicado: al abrir la pantalla de perfil se avisa y el siguiente guardado exige un tipo; la búsqueda sin filtros no cambia.
- [Hacer obligatorio el tipo rompe a un cliente que guarde el perfil sin `skillTypes`] → El único cliente es la pantalla de perfil, que se actualiza en este change; el despliegue es conjunto. Quien reciba el 400 ve el motivo en `details`.
- [Quien elige «Sin habilidades destacadas» por salir del paso queda sin visibilidad en búsquedas por tipo] → Aceptado: es la declaración de la persona; sigue apareciendo por texto y sin filtros.
- [Etiquetas autodeclaradas pueden no ser exactas] → Aceptado: son una ayuda para acotar, no una verificación; el texto libre sigue disponible.
- [Lista de opciones duplicada entre backend y frontend] → Una prueba del frontend comprueba los valores esperados y `docs/api.md` los lista; cambiar una lista sin la otra se detecta en revisión y en la prueba de contrato.
- [Filtrar por varios tipos y rangos agrega coste a la consulta] → Índice por `skill_type`; el volumen actual es pequeño.

## Migration Plan

Despliegue conjunto: Flyway aplica `V2` al arrancar el backend y el frontend nuevo sigue funcionando con perfiles sin etiquetas, que deberán completar un tipo al guardar. Backend y frontend se despliegan juntos, porque el backend nuevo exige `skillTypes` en el `PUT`. Rollback: revertir el despliegue; la columna y la tabla nuevas no afectan a la versión anterior (columna nullable, tabla aparte). No requiere variables de entorno ni datos de arranque.
