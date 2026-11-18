# Tasks

## 1. Backend: identidad recortada en la búsqueda de perfiles

- [x] 1.1 Agregar `displayName` en la capa de aplicación de `profiles` (primer token + inicial del segundo con punto; un token se devuelve igual; espacios normalizados; vacío si está en blanco) y usarlo en `JobSeekerProfileService.search`; verificar con `JobSeekerProfileServiceTest` (nombre y apellido, un solo nombre, varios espacios, tres palabras, nombre en blanco)
- [x] 1.2 Extender la prueba de contrato de `GET /api/profiles` para verificar el sobre completo (`data`, `code`, `msg`, `details`, `timestamp`, `path`; sin `status`, `statusCode` ni `error`), `fullName` recortado, ausencia de teléfono, documento, dirección e `id`, y los errores 401 `UNAUTHENTICATED` y 400 `INVALID_PARAMETER` (sort y paginación); verificar con `ApiContractIntegrationTest`/`PaginationContractTest` ajustadas
- [x] 1.3 Verificar con `ProfileSearchIntegrationTest` (PostgreSQL real) que `q` ausente, vacío y presente siguen funcionando y que el `fullName` devuelto está recortado
- [x] 1.4 Documentar en `docs/api.md` que `GET /profiles` devuelve el nombre recortado y ajustar `scripts/e2e-api.ps1` si valida `fullName` de la búsqueda; verificar leyendo la fila de `GET /profiles` y ejecutando el script contra el backend local

## 2. Frontend: servicio de búsqueda de perfiles

- [x] 2.1 Crear `core/profiles/profiles-api.service.ts` con el modelo `PublicProfile` y `search({ q, page, size, sort })` sobre `ApiHttpService.get<Page<PublicProfile>>`, enviando `q` solo si tiene texto tras `trim`; verificar con `profiles-api.service.spec.ts` (sin `q`, con `q`, `page`, `sort`, desenvuelve `data`)

## 3. Frontend: página «Buscar trabajadores»

- [x] 3.1 Crear `features/profiles/pages/profile-search/` con `.ts`, `.html` y `.css`, reutilizando `shared/ui`: campo de texto, selector de orden (`updatedAt,desc` / `updatedAt,asc`), tarjetas con nombre recortado, habilidades, experiencia, descripción y fecha, paginación sobre `data.page`, aviso de que el contacto solo se comparte cuando la persona se postula, y ningún elemento de contacto; verificar con `profile-search-page.component.spec.ts` (render de tarjetas, ausencia de teléfono y botón de contacto, aviso visible)
- [x] 3.2 Implementar los estados de la pantalla: carga con texto contextual, `aria-busy` y `role="status"`, campo y acciones deshabilitados durante la solicitud, resultados previos conservados al recargar, vacío sin error, y error con el `msg` del sobre sin bloquear; verificar con casos del mismo spec (cargando, sin resultados, error, cambio de página y de orden, texto en blanco)
- [x] 3.3 Agregar la ruta lazy `workers` con `authGuard` y título «Buscar trabajadores» y el enlace de acceso en la navegación (o en la página de inicio si no hay navegación común); verificar con una prueba de rutas o el spec de la página y `ng build` sin errores

## 4. Verificación final

- [x] 4.1 Ejecutar la suite completa del backend (`EnvelopeCoverageTest` incluida) sin pruebas omitidas, y comprobar que ningún controlador devuelve `Page`, `List`, `void` ni `ResponseEntity` sin `ApiResponse`
- [x] 4.2 Ejecutar `ng test` y `ng build` del frontend sin pruebas omitidas
- [ ] 4.3 Comprobar manualmente en el backend y frontend locales que la búsqueda muestra nombres recortados, que no aparece ningún contacto, y que sin sesión se redirige a iniciar sesión
