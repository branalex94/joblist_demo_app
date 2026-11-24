# Tasks

## 1. Frontend: servicio de roles de la cuenta

- [ ] 1.1 Crear `core/auth/account-roles.service.ts` con las señales de solo lectura `roles` y `state` (`'loading' | 'ready' | 'unavailable'`): consulta `AccountApiService.getProfile()` una vez al haber sesión (depende de «hay sesión» y no del token), cancela la consulta anterior si la sesión cambia mientras llega, y se reinicia al cerrar sesión; verificar con `account-roles.service.spec.ts` (sin sesión no consulta y los roles están vacíos, con sesión pasa de `loading` a `ready` con los roles de `GET /me`, un fallo deja `unavailable`, renovar el token no vuelve a consultar, cerrar sesión e iniciar otra consulta de nuevo y no hereda los roles, una respuesta tardía de la sesión anterior se descarta)
- [ ] 1.2 Formatear con Prettier los archivos de la sección y verificar con `npm run format:check` y `ng test`

## 2. Frontend: perfiles de navegación

- [ ] 2.1 Crear `core/layout/app-header/nav-profiles.ts` con el tipo `NavProfile`, la tabla `NAV_PROFILES` (cada enlace definido una sola vez y reutilizado por los perfiles, con «Avisos» marcado para su indicador y «Moderación» hacia `/admin/offers`), los enlaces comunes de la carga y la función pura `resolveNavProfile(hasSession, roles)` con la precedencia personal de moderación, empresa y persona común; verificar con `nav-profiles.spec.ts`: la lista exacta de enlaces y sus rutas de cada perfil según el spec, la precedencia (`EMPLOYER` más `MODERATOR` es `staff`, `USER` más `EMPLOYER` es `employer`, `ADMIN` solo es `staff`), sin sesión es `guest` aunque lleguen roles, roles vacíos o desconocidos dan `member`, y ningún perfil repite una ruta
- [ ] 2.2 Formatear con Prettier los archivos de la sección y verificar con `npm run format:check` y `ng test`

## 3. Frontend: cabecera

- [ ] 3.1 Reescribir la plantilla y el componente de `app-header` para recorrer `NAV_PROFILES[profile]` con el perfil que resuelve `AccountRolesService` (`loading` muestra los enlaces comunes, `unavailable` el perfil `member`, `ready` el perfil resuelto) conservando el indicador de avisos sin leer y «Cerrar sesión» al final del perfil con sesión; sin condiciones por rol en la plantilla; verificar con `app-header.component.spec.ts` (cada perfil muestra exactamente sus enlaces y rutas según el spec, mientras cargan los roles solo los comunes y después los del perfil, con `GET /me` fallido los de persona común sin error visible, `EMPLOYER` más `MODERATOR` ve los de moderación, el indicador sigue en «Avisos», el visitante no dispara `GET /me`)
- [ ] 3.2 Eliminar `shared/ui/admin-link` (componente y spec), quitar su uso de `app-header` y comprobar que ya no queda ninguna referencia (`app-admin-link`, `AdminLinkComponent`); ajustar los specs que contaban las peticiones a `GET /me` de la cabecera (`app.routes.spec.ts`, `auth.guards.spec.ts`, `app-shell.component.spec.ts`); verificar con `ng test` y `ng build` sin referencias huérfanas
- [ ] 3.3 Formatear con Prettier los archivos de la sección y verificar con `npm run format:check`, `ng test` y `ng build`

## 4. Verificación final

- [ ] 4.1 Ejecutar la suite del frontend (`ng test`, `ng build` y `npm run format:check`) sin pruebas omitidas; el backend no cambia, pero ejecutar `scripts/e2e-api.ps1` contra Compose para confirmar que `GET /me` y los flujos siguen igual
- [ ] 4.2 Recorrer en el navegador con las cuentas de `docs/dev-test-users.md`: una persona común ve la cabecera completa, una empresa no ve «Mis postulaciones» ni «Mi perfil laboral», un moderador y un administrador ven solo «Oportunidades», «Moderación», «Avisos», «Mi cuenta» y «Cerrar sesión», y al cerrar sesión e iniciar con otra cuenta cambia la cabecera sin recargar (verificación manual)

## Workflow follow-up

- **Orden de archivo:** este change se archiva después de `add-moderation-notices-ui` (#14) y de `fix-offer-apply-eligibility` (#36); los tres modifican «Navegación global» de `home-dashboards` y este parte del texto que dejan los otros dos. Al implementar #36, su tarea 5.2 (ocultar «Mis postulaciones» en la cabecera con `isEmployer`) queda sustituida por esta tabla: si este change se implementa antes, #36 solo conserva el guard de la ruta y la sección del dashboard.
- Al archivar, agregar el change como ✅ en `docs/orden-de-implementacion.md` (fila #37, Ola 7) y dejar el siguiente recomendado.
- Anotar en `docs/TODO.md`: unificar la navegación de las pantallas administrativas (hoy cada una repite su cabecera) y que `ReporterAccountService` reutilice `AccountRolesService`.
