# Proposal

## Why

`GET /api/profiles` **sin el parámetro `q` responde 500**. Con `q` funciona. El log del backend muestra `ERROR: function lower(bytea) does not exist`.

La causa es la consulta de `JobSeekerProfileRepository.searchAvailable`:

```
and (:text is null or lower(p.skills) like lower(concat('%', :text, '%')) …
```

Cuando el servicio pasa `text = null`, PostgreSQL recibe el parámetro sin tipo (como `bytea`) y falla al aplicar `lower`. La búsqueda de ofertas evita el problema normalizando el texto a `""` en el servicio y comparando con `:text = ''`. Solo ocurre en PostgreSQL, por eso ninguna prueba unitaria lo detecta.

El spec ya exige el comportamiento correcto: un usuario autenticado que consulta perfiles disponibles recibe los perfiles activos. Hoy la consulta sin texto, que es lo primero que haría la pantalla de `add-profile-search-ui`, falla.

## What Changes

- Corregir `searchAvailable` siguiendo el patrón de ofertas: el servicio normaliza el texto ausente, vacío o en blanco a `""` y la consulta compara con `:text = ''`, de modo que nunca se envía un parámetro nulo sin tipo a `lower`.
- Agregar pruebas de integración contra PostgreSQL real (Testcontainers, reutilizando `PostgresIntegrationTest`) para:
  - Perfiles: búsqueda sin texto, con texto vacío o en blanco, con texto, sin coincidencias y con `sort` solicitado.
  - Ofertas (`searchPublic`): `text`, `categoryId`, `type` y `municipality` ausentes o vacíos, solos y combinados.
- Si las pruebas encuentran otro fallo con parámetros opcionales o con el orden (la consulta de perfiles trae un `order by` fijo que podría ignorar `sort`), se corrige dentro de este mismo change.
- Hacer explícitos en el spec los escenarios de búsqueda de perfiles sin texto (ausente, vacío o en blanco), sin sesión, con orden solicitado y con orden o paginación inválidos.

## Endpoints

- `GET /api/profiles` (modificado en comportamiento): antes respondía 500 `INTERNAL_ERROR` sin `q`; ahora responde 200 `OK` con la página de perfiles. Cumple el contrato de la API (sobre completo, colección paginada, errores con `code` estable).
- `GET /api/offers` (solo verificado; se modifica únicamente si las pruebas encuentran un fallo).

## Estándares aplicables

Este change no define ni modifica ningún estándar; cumple los vigentes:

- Contrato de la API (spec `api-contract`): sobre `ApiResponse` completo, 401 `UNAUTHENTICATED`, 400 `INVALID_PARAMETER` para `sort` o paginación inválidos, colección paginada con orden por defecto y lista blanca de `sort`.
- Patrón de ofertas para texto opcional (normalizar a `""` y comparar con `:text = ''`), que este change adopta también en perfiles.
- Pruebas de integración contra PostgreSQL real con `PostgresIntegrationTest`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `job-seeker-profiles`: el requisito «Consulta autorizada de perfiles laborales» agrega los escenarios de búsqueda sin texto, sin sesión, con orden solicitado y con orden o paginación inválidos.

## Impact

- Backend: `JobSeekerProfileRepository`, `JobSeekerProfileService`, y posiblemente `JobOfferRepository` y `OfferService` si las pruebas encuentran un fallo; además pruebas de integración nuevas.
- Sin cambios de esquema.
- Frontend: no se afecta (la forma de la respuesta no cambia; hoy el endpoint solo fallaba).
- `scripts/e2e-api.ps1`: no se afecta; se verifica en la sección final.
- `docs/api.md`: no requiere cambios; ya lista `q` y la lista blanca `updatedAt`, y se verifica en la sección final.
- Debe resolverse antes de `add-profile-search-ui`.

## Configuración para producción

No requiere.

## Pendientes

Ninguno.
