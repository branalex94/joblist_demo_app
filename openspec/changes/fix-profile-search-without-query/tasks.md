## 1. Corrección de la búsqueda de perfiles

- [x] 1.1 Cambiar `JobSeekerProfileService.search` para normalizar `q` ausente, vacío o en blanco a `""` en lugar de `null`; verificar con `JobSeekerProfileServiceTest` actualizado, que comprueba que el repositorio recibe `""` cuando no hay texto
- [x] 1.2 Cambiar `JobSeekerProfileRepository.searchAvailable` para usar `:text = ''` en lugar de `:text is null`; verificar con la prueba de integración de la sección 2

## 2. Pruebas de integración de perfiles en PostgreSQL

- [x] 2.1 Crear una prueba sobre `PostgresIntegrationTest` para la búsqueda de perfiles: sin `q`, `q` vacío y `q` en blanco devuelven 200 con los perfiles disponibles y visibles, ordenados por actualización descendente; verificar que pasa y que falla si se revierte la tarea 1.2
- [x] 2.2 Cubrir búsqueda con texto sin distinguir mayúsculas, sin coincidencias (`content` vacío, `totalElements` 0) y exclusión de perfiles no disponibles o no visibles; verificar con la misma clase de prueba
- [x] 2.3 Verificar el sobre de éxito completo (`data`, `code` OK, `msg`, `details` vacío, `timestamp`, `path`, página `{ content, page }`), la ausencia de `status`, `statusCode` y `error`, y que los datos de contacto no aparecen en los perfiles
- [x] 2.4 Prueba de contrato de los errores: sin sesión responde 401 `UNAUTHENTICATED`, y `sort` desconocido o paginación inválida responden 400 `INVALID_PARAMETER`, ambos con `data` nulo; verificar con la prueba de contrato de perfiles
- [x] 2.5 Probar `sort=updatedAt,asc` y el desempate por `id` contra PostgreSQL: debe devolver del más antiguo al más reciente y no repetir elementos entre páginas; si el `order by` fijo de la consulta lo impide, corregir la consulta en esta tarea y dejar la prueba como regresión

## 3. Pruebas de integración de ofertas en PostgreSQL

- [x] 3.1 Crear una prueba de `searchPublic` con `text`, `categoryId`, `type` y `municipality` ausentes o vacíos: ninguna combinación responde 500; verificar con la nueva prueba de integración de ofertas
- [x] 3.2 Cubrir cada filtro solo y combinado, y que solo aparecen ofertas activas; verificar con la misma prueba
- [x] 3.3 Si alguna prueba de ofertas falla, corregir `OfferService` o `JobOfferRepository` con el mismo patrón y dejar la prueba como regresión; verificar que la prueba pasa tras la corrección

## 4. Verificación

- [ ] 4.1 Ejecutar la suite completa del backend (`./mvnw test`, con `EnvelopeCoverageTest` incluida) con Docker disponible y confirmar que las pruebas de integración no se omiten; ejecutar también `ng test` y `ng build` para confirmar que el frontend sigue en verde sin cambios
- [ ] 4.2 Ejecutar `openspec validate fix-profile-search-without-query` y confirmar que el change es válido
- [ ] 4.3 Comprobar que `docs/api.md` (parámetro `q`, orden por defecto y lista blanca `updatedAt`) y `scripts/e2e-api.ps1` coinciden con el comportamiento final; verificar releyéndolos contra el spec y la prueba de la tarea 2.4
