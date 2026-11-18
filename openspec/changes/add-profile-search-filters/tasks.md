# Tasks

## 1. Backend: modelo de datos de las etiquetas

- [x] 1.1 Crear los enums `ExperienceRange` y `SkillType` en `profiles/domain`, agregar `experienceRange` y `skillTypes` (`@ElementCollection`, `@BatchSize(50)`) a `JobSeekerProfile` con su método de actualización, y crear `V2__add_profile_search_labels.sql` (columna, tabla, `CHECK` de los cuatro rangos y los doce tipos, incluido `NONE`, e índice por `skill_type`) en el mismo commit; verificar con `SchemaMigrationTest` (requiere Docker) y una prueba unitaria de `JobSeekerProfile` que cubra guardar, reemplazar y vaciar etiquetas

## 2. Backend: etiquetas en el perfil propio y en los DTO

- [x] 2.1 Agregar `experienceRange` y `skillTypes` a `SaveJobSeekerProfileRequest` (`skillTypes` con `@NotEmpty`, `@Size(max = 3)` y la restricción de que `NONE` no se combine con otro tipo; sin valor por defecto), `JobSeekerProfileResponse` y `PublicJobSeekerProfileResponse`, y propagarlos en `JobSeekerProfileService.save`, `ownProfile` y `search`; verificar con `JobSeekerProfileServiceTest` y una prueba de validación del request (guardar, reemplazar, `NONE` solo, `NONE` con otro tipo, vacío, más de tres, perfil anterior sin etiquetas, nombre recortado intacto)
- [x] 2.2 Probar el contrato de `PUT` y `GET /api/profiles/me`: sobre completo de éxito (seis campos, sin `status`, `statusCode` ni `error`), etiquetas guardadas y devueltas, tipos repetidos colapsados, `["NONE"]` aceptado, sin `experienceRange` aceptado, perfil anterior con `null` y `[]`, valor desconocido 400 `MALFORMED_REQUEST`, `skillTypes` ausente, nulo o vacío, más de tres, y `NONE` con otro tipo, cada uno 400 `VALIDATION_FAILED` con `details` en `skillTypes`, y 401 `UNAUTHENTICATED`; verificar con `ApiContractIntegrationTest` y las pruebas de contrato de perfiles ajustadas, y actualizar las pruebas existentes que hacen `PUT /profiles/me` sin `skillTypes`

## 3. Backend: filtros de búsqueda

- [x] 3.1 Ampliar `searchAvailable` con `filterRanges`/`ranges` y `filterSkills`/`skills` (booleano más lista marcador, `exists` para los tipos) y agregar los parámetros `experienceRanges` y `skillTypes` (`List<Enum>`) a `JobSeekerProfileController.search`, sin pasar nunca un nulo a la consulta; verificar con `JobSeekerProfileServiceTest` (listas ausentes, vacías y presentes llegan al repositorio como booleano y lista no vacía)
- [x] 3.2 Probar contra PostgreSQL real con `ProfileSearchIntegrationTest`: cada filtro ausente, vacío y presente, un rango, varios rangos (coma y parámetro repetido), varios tipos sin repetir perfiles ni inflar `totalElements`, filtros combinados con `q`, perfiles sin etiquetas excluidos con filtro activo e incluidos sin él, sin coincidencias (`content` `[]`), paginación y `sort=updatedAt,asc` con filtros sin repetir elementos entre páginas, y que los perfiles no disponibles o no visibles siguen ocultos
- [x] 3.3 Probar los errores de `GET /api/profiles` con filtros: valor desconocido de `experienceRanges` o `skillTypes` es 400 `INVALID_PARAMETER` con `details[0].field` del parámetro, y sin sesión 401 `UNAUTHENTICATED`; verificar con `PaginationContractTest` y `ErrorEndpointsContractTest` ajustadas
- [ ] 3.4 Documentar en `docs/api.md` los parámetros, los valores válidos de ambos enums, los campos nuevos de `/profiles` y `/profiles/me`, que `PUT /profiles/me` exige `skillTypes` (de uno a tres, `NONE` exclusivo) y que las etiquetas faltantes excluyen al perfil de la búsqueda filtrada; revisar `scripts/e2e-api.ps1` (hoy no usa `/profiles`) y ajustarlo solo si guarda o consulta perfiles; verificar leyendo la tabla de endpoints y ejecutando el script contra el backend local

## 4. Frontend: componente de selección múltiple

- [x] 4.1 Crear `shared/ui/multi-select/` (`.ts`, `.html`, `.css`) con etiqueta, opciones, selección, `max` opcional, `exclusiveValue` opcional (marcarlo desmarca los demás y viceversa), `disabled`, resumen («Todos», «N seleccionados»), `aria-expanded` y `aria-haspopup`, cierre con Escape y clic fuera, y operación con teclado; verificar con `multi-select.component.spec.ts` (marcar y desmarcar, resumen, límite `max`, valor exclusivo en ambos sentidos, deshabilitado, Escape)

## 5. Frontend: filtros en la búsqueda de trabajadores

- [x] 5.1 Crear `core/profiles/profile-labels.ts` con las opciones y el texto en español de ambos enums, y ampliar `PublicProfile` y `ProfilesApiService.search` con `experienceRanges` y `skillTypes` (un solo parámetro separado por comas, solo si hay valores); verificar con `profiles-api.service.spec.ts` (sin filtros, un valor, varios valores) y una prueba que fije los valores y textos esperados
- [x] 5.2 Agregar a `profile-search-page` los dos `app-multi-select` separados, el botón «Limpiar filtros», las etiquetas en la tarjeta con `app-badge` y el mensaje de vacío con filtros; cada cambio pide la página 0 y los filtros se conservan al cambiar de página, de orden o de texto; verificar con `profile-search-page.component.spec.ts` (opciones, envío de parámetros, página 0 al cambiar, cambio de página con filtros, limpiar, etiquetas en tarjeta, vacío con filtros)

## 6. Frontend: etiquetas en el perfil laboral

- [x] 6.1 Agregar a `job-seeker-profile-page` el selector de rango de experiencia (con opción vacía) y el `app-multi-select` de tipos con `max` 3 y `exclusiveValue` `NONE`, con un validador que impide guardar sin al menos un tipo y muestra el motivo; cargar las etiquetas guardadas, enviarlas en el `PUT` y mostrar el aviso en un perfil anterior sin tipos; verificar con el spec de la página (carga de etiquetas, límite de tres, `NONE` exclusivo, guardado bloqueado sin tipo, guardado con tipo y sin rango, aviso del perfil anterior) y actualizar el spec existente de la página si guarda sin tipos

## 7. Verificación final

- [ ] 7.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` y `SchemaMigrationTest` incluidas) sin pruebas omitidas, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`
- [ ] 7.2 Ejecutar `ng test` y `ng build` del frontend sin pruebas omitidas
- [ ] 7.3 Con el stack local reconstruido (`docker compose up -d --build`), comprobar manualmente que `V2` se aplica sobre el volumen existente, que un perfil etiquetado aparece al filtrar por sus etiquetas y uno sin etiquetas no, que guardar sin tipo de habilidad se bloquea y que «Sin habilidades destacadas» es exclusiva, y que los selectores se operan con teclado

## Workflow follow-up

- Implementar y archivar `add-profile-search-ui` antes de aplicar este change.
- Archivar con `/opsx:archive` al terminar.
