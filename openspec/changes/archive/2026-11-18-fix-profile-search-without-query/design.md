## Context

`GET /api/profiles` falla con 500 cuando no llega `q`. `JobSeekerProfileService.search` normaliza el texto con `cleanOptional`, que devuelve `null` si falta, está vacío o en blanco, y `JobSeekerProfileRepository.searchAvailable` lo recibe en `(:text is null or lower(p.skills) like lower(concat('%', :text, '%')) ...)`. PostgreSQL recibe el parámetro nulo sin tipo (`bytea`) y rechaza `lower(bytea)`. Con H2 o con mocks no ocurre, por eso las pruebas actuales no lo ven.

La búsqueda de ofertas ya evita el fallo: `OfferService.searchPublic` convierte el texto y el municipio ausentes en `""`, y `JobOfferRepository.searchPublic` compara con `:text = ''` y `:municipality = ''`. Esa misma consulta usa `:categoryId is null` y `:type is null`, que no se ha verificado contra PostgreSQL.

`PostgresIntegrationTest` ya arranca la aplicación completa con Testcontainers (PostgreSQL 16, Flyway) y omite las pruebas si no hay Docker.

## Goals / Non-Goals

**Goals:**
- Que la búsqueda de perfiles sin texto, vacío o en blanco responda 200 con los perfiles disponibles y visibles.
- Dejar evidencia contra PostgreSQL real de que la búsqueda de perfiles y la de ofertas toleran todos sus parámetros opcionales ausentes.

**Non-Goals:**
- Cambiar la API, el esquema, el orden por defecto o el frontend.
- Reescribir las consultas con criterios dinámicos (Specification/Criteria).

## Decisions

**Seguir el patrón de ofertas (opción A).** El servicio normaliza el texto ausente, vacío o en blanco a `""` y la consulta compara con `:text = ''`. Así nunca se envía un parámetro nulo sin tipo a `lower`. Alternativas descartadas: `cast(:text as string)` en la consulta, que conserva `null` pero añade ruido JPQL y depende de la traducción de Hibernate; y una consulta dinámica, que excede el alcance de un arreglo.

**Prueba de integración sobre `PostgresIntegrationTest`, a través del servicio o el endpoint real**, no con mocks del repositorio. Datos propios por prueba, que se limpian al terminar, porque el contexto y la base se comparten. Cubre perfiles (sin `q`, `q` vacío, `q` en blanco, con texto en distinto caso, sin coincidencias, excluye no disponibles y no visibles) y ofertas (`text`, `categoryId`, `type` y `municipality` ausentes o vacíos, solos y combinados).

**Los fallos que revelen las pruebas de ofertas se corrigen en este change**, con el mismo patrón: normalizar en el servicio y comparar en la consulta sin pasar nulos sin tipo a funciones de texto. Si `categoryId` o `type` nulos funcionan, no se modifican.

## Risks / Trade-offs

- [Docker no disponible: las pruebas se omiten y el fallo podría volver sin detectarse] → Correr la suite con Docker antes de dar el change por terminado y mencionarlo en la verificación.
- [La convención `""` sigue siendo frágil para consultas futuras] → Las pruebas contra PostgreSQL son la red de seguridad; no se introduce una abstracción nueva.
- [Las pruebas de ofertas pueden destapar más fallos y ampliar el trabajo] → Es intencional; se corrigen aquí.

## Migration Plan

Sin migración de datos ni de esquema. Se despliega como cualquier cambio de backend; no requiere configuración. Revertir es revertir el commit.

## Open Questions

Ninguna.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Sobre `ApiResponse` en la firma | `GET /api/profiles` ya devuelve `ApiResponse<PageResponse<PublicJobSeekerProfileResponse>>`; no cambia. `EnvelopeCoverageTest` lo verifica. |
| Colección paginada | `PageResponse.of` sobre una consulta paginada en la base de datos; no se pagina en memoria. |
| Orden por defecto y lista blanca | Orden por defecto `updatedAt` descendente con `id` de desempate y lista blanca de `sort` igual a `updatedAt`, aplicados con `PageRequests.resolve`. Se verifica que el `order by` fijo de la consulta no anule un `sort` solicitado. |
| Errores con `code` estable | Solo `UNAUTHENTICATED` (401, sin sesión) e `INVALID_PARAMETER` (400, `sort` o paginación inválidos); ambos existen en `ErrorCode`, no se crean códigos nuevos y el catálogo de `docs/api.md` no cambia. |
| Texto opcional en consultas | Patrón de ofertas: normalizar a `""` en el servicio y comparar con `:text = ''`. Las pruebas contra PostgreSQL real son su verificación; no se introduce una abstracción nueva. |
| Prueba de contrato | Prueba de forma con los seis campos del sobre y de los errores 401 y 400, además de las pruebas de integración. |
| Frontend, `docs/api.md` y `scripts/e2e-api.ps1` | Sin cambios; se comprueba que siguen coincidiendo con el comportamiento final. |
