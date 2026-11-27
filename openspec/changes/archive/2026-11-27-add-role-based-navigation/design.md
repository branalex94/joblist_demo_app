## Context

Motivación y alcance en `proposal.md`. Estado actual verificado en el código:

- `app-header` define tres listas (`PUBLIC_LINKS`, `GUEST_LINKS`, `MEMBER_LINKS`) y su plantilla elige entre ellas con `@if (session.isAuthenticated())`. «Avisos» lleva una marca `unread` para su indicador (`add-moderation-notices-ui`).
- «Moderación» y «Cerrar sesión» no salen de las listas: son componentes aparte (`app-admin-link` y `app-logout-button`). `app-admin-link` consulta `GET /me` por su cuenta y muestra el enlace si los roles incluyen `ADMIN` o `MODERATOR` (`core/auth/roles.ts`).
- `GET /me` devuelve `roles` como lista de textos (`USER`, `EMPLOYER`, `MODERATOR`, `ADMIN`). Hoy se consulta desde `AdminLinkComponent`, `ReporterAccountService` y varias pantallas, cada una por su cuenta.
- Las pantallas administrativas viven fuera del layout y repiten su propia cabecera y navegación.
- Tras `fix-offer-apply-eligibility` (#36) la cabecera ocultará «Mis postulaciones» a las empresas con una condición suelta (`isEmployer`); este change la reemplaza por la tabla de perfiles.

## Goals / Non-Goals

**Goals:** una sola regla, legible y comprobable, que diga qué enlaces ve cada perfil; una sola consulta de roles para la cabecera; una plantilla sin condiciones por rol.

**Non-Goals:** control de acceso (ni guards nuevos ni cambios en el servidor), la navegación de `/admin/*`, el dashboard por rol y los demás consumidores de roles (ver «Fuera de alcance» del proposal).

## Decisions

### 1. Estrategia por perfil: una tabla y una función pura

```
NavProfile = 'guest' | 'member' | 'employer' | 'staff'

NAV_PROFILES: Record<NavProfile, readonly NavLink[]>     // la «estrategia»: qué ofrece cada perfil
resolveNavProfile(hasSession, roles): NavProfile          // precedencia: staff > employer > member
```

- `resolveNavProfile` sin sesión da `guest`; con sesión, `staff` si los roles incluyen `ADMIN` o `MODERATOR`, si no `employer` si incluyen `EMPLOYER`, y si no `member`.
- La plantilla recorre `NAV_PROFILES[profile]` y no conoce ningún rol. «Moderación» y «Avisos» son entradas de la tabla (`path` y `unread`); «Cerrar sesión» sigue siendo su componente, que el perfil con sesión añade al final.
- Los enlaces comunes mientras cargan los roles son una lista aparte (`COMMON_MEMBER_LINKS`), de la que las tablas de `member`, `employer` y `staff` reutilizan las entradas, de modo que cada enlace se define una sola vez.

*Alternativas descartadas:*
- **`switch` sobre el rol en la plantilla o el componente:** vuelve a mezclar la regla con la vista, y agregar un rol exige tocar el `switch` y la plantilla; la tabla permite verla completa de un vistazo y probarla sin renderizar.
- **Clases `Strategy` con interfaz** (`NavStrategy.links()`): el comportamiento es solo datos; una clase por perfil agrega ceremonia sin comportamiento que variar. Si más adelante un perfil necesitara lógica propia (un enlace condicionado a otro dato), la tabla puede pasar a objetos sin cambiar a quien la consume, porque el único punto de acceso es `NAV_PROFILES[profile]`.
- **Un enlace por rol con `roles: []` en cada entrada** (filtrar una sola lista): se lee peor para la precedencia y da lugar a combinaciones que nadie definió (una cuenta con dos roles vería la unión de ambos).

### 2. Precedencia explícita para varios roles

Una cuenta puede tener varios roles (`USER` más `EMPLOYER`, o `EMPLOYER` más `MODERATOR`). Gana un único perfil, no la unión: el personal de moderación ve la navegación de moderación aunque también sea empresa, y la empresa ve la suya aunque también tenga `USER`. Es una regla de interfaz: la persona no pierde capacidades, solo no se le ofrecen todos los enlaces a la vez.

### 3. `AccountRolesService`: una consulta por sesión

`core/auth/account-roles.service.ts` expone `roles` (`readonly string[]`) y `state` (`'loading' | 'ready' | 'unavailable'`) como señales de solo lectura. Con el mismo patrón de `ReporterAccountService`:

- Depende de «hay sesión» (no del token), de modo que renovar el token no vuelve a consultar.
- Al iniciar sesión pasa a `loading` y consulta `AccountApiService.getProfile()`; al cerrarla se reinicia (así una sesión nueva con otra cuenta no hereda los roles anteriores).
- Cancela la consulta anterior si la sesión cambia mientras llega.

La cabecera resuelve: `loading` → enlaces comunes; `unavailable` → perfil `member`; `ready` → `resolveNavProfile(roles)`.

### 4. `app-admin-link` desaparece

Su único uso es la cabecera y su consulta se vuelve redundante. Se elimina junto con su spec; `hasAdministrativeRole` de `core/auth/roles.ts` se conserva (lo usan `adminGuard` y la resolución del perfil).

### 5. La tabla en el spec

Los enlaces por perfil se fijan en el requisito «Navegación global» de `home-dashboards`, con un escenario por perfil, de modo que un cambio en la tabla sea un cambio de spec.

## Cumplimiento

| Estándar | Cómo se cumple |
|---|---|
| Componente con `.ts`, `.html` y `.css` separados (punto 3) | `app-header` los conserva; la tabla y la resolución van en `nav-profiles.ts`, sin lógica en la plantilla |
| Un archivo de lógica de negocio, un archivo de prueba | `nav-profiles.spec.ts`, `account-roles.service.spec.ts` y `app-header.component.spec.ts` |
| Reutilizar servicios y patrones (punto 7) | `AccountApiService`, el patrón de `ReporterAccountService` para la sesión y `hasAdministrativeRole` |
| Estados de carga (punto 11) | La cabecera muestra los enlaces comunes mientras llegan los roles; no queda vacía |
| Lecturas por `ApiHttpService` y envoltorio `ApiResponse` | `GET /me` por `AccountApiService`, sin tocar el contrato |
| Formato de HTML y CSS | Prettier en cada sección y `format:check` al final |
| Un estado fallido no bloquea la interfaz | `unavailable` cae al perfil `member` sin mostrar errores |

No hay desviaciones ni patrones nuevos que documentar como estándar fuera de este change.

## Risks / Trade-offs

- **[La cabecera cambia cuando llegan los roles]** → Aparecen los enlaces propios del perfil unos instantes después de los comunes; ya pasa hoy con «Moderación». Se prefiere eso a mostrar enlaces equivocados y quitarlos.
- **[Un moderador no ve «Publicar oferta» pero puede abrirla por dirección]** → Es lo pedido (navegación, no acceso); lo fija un escenario para que nadie lo tome por un fallo. Bloquear rutas es otro change.
- **[«Mi perfil laboral» oculto a las empresas]** → Es el perfil de quien busca empleo, y una empresa no se postula. Si una empresa necesitara su perfil laboral, es una decisión de producto que cambia esta tabla (una fila).
- **[Tres changes tocan «Navegación global»]** → #14, #36 y este se archivan en ese orden; este parte del texto que dejan los otros dos.
- **[Una consulta más a `GET /me` mientras `ReporterAccountService` consulta la suya]** → Hoy ya hay varias; esta reemplaza la de `app-admin-link`, así que el total no aumenta. Unificarlas queda para un change posterior.

## Migration Plan

Solo frontend, sin migraciones ni configuración; se despliega con el resto. Reversión: revertir el change.

## Open Questions

- Ninguna que cambie specs o tareas. Si «Oportunidades» debe seguir visible para el personal de moderación o si «Buscar trabajadores» debe estarlo para las empresas y no para la persona común, es una fila de la tabla.
