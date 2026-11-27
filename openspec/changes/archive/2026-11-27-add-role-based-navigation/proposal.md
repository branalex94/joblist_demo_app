# Proposal

## Why

La cabecera global (`app-header`) ofrece los mismos enlaces a cualquier persona con sesión: «Publicar oferta», «Mis ofertas», «Mis postulaciones», «Mi perfil laboral», «Buscar trabajadores», «Avisos» y «Mi cuenta». Solo «Moderación» depende del rol, y lo decide otro componente (`app-admin-link`) con su propia consulta a `GET /me`. El resultado no encaja con quien usa la plataforma:

- Una **empresa** ve «Mis postulaciones» y «Mi perfil laboral», que son de quien busca empleo.
- Un **moderador o administrador** ve enlaces personales (publicar, postulaciones, perfil laboral) que no usa, mezclados con «Moderación».
- La decisión está repartida en condiciones sueltas dentro de la plantilla: cada regla nueva (ya hay una pendiente en `fix-offer-apply-eligibility`) se vuelve otro `@if`, y las cuentas con más de un rol (por ejemplo `USER` y `EMPLOYER`) no tienen una regla de precedencia.

Es una decisión de interfaz, no de seguridad: el servidor ya protege cada acción por rol (`/api/admin/**`, `EMPLOYER_CANNOT_APPLY`, etc.).

## What Changes

- **La cabecera se arma con una estrategia por perfil de navegación.** Una tabla `perfil → enlaces` reemplaza las condiciones de la plantilla: la plantilla solo recorre la lista del perfil resuelto. Agregar un rol o mover un enlace es editar la tabla.
- **Perfiles** (la precedencia, de mayor a menor, resuelve las cuentas con varios roles):

  | Perfil | Quién | Enlaces |
  |---|---|---|
  | `guest` | sin sesión | Oportunidades · Iniciar sesión · Crear cuenta |
  | `staff` | `ADMIN` o `MODERATOR` | Oportunidades · Moderación · Avisos · Mi cuenta · Cerrar sesión |
  | `employer` | `EMPLOYER` | Oportunidades · Publicar oferta · Mis ofertas · Buscar trabajadores · Avisos · Mi cuenta · Cerrar sesión |
  | `member` | `USER` solamente | Oportunidades · Publicar oferta · Mis ofertas · Mis postulaciones · Mi perfil laboral · Buscar trabajadores · Avisos · Mi cuenta · Cerrar sesión |

  «Moderación» abre `/admin/offers`, desde donde cada pantalla administrativa ofrece su propia navegación (reportes, usuarios, verificación de empresas, categorías).
- **Una sola fuente de roles.** Un servicio `AccountRolesService` consulta `GET /me` una vez por sesión y expone los roles y el estado de carga. La cabecera lo usa y `app-admin-link` desaparece, junto con su consulta propia.
- **Mientras no se conocen los roles** la cabecera muestra solo los enlaces comunes (Oportunidades, Avisos, Mi cuenta y Cerrar sesión), y si `GET /me` falla usa el perfil `member`, que es lo que ve hoy cualquier persona.
- **Solo navegación:** las rutas no se bloquean por rol (salvo los guards que ya existen) y ningún endpoint cambia. Quien abre una dirección a mano sigue llegando a ella.

### Endpoints

Ninguno nuevo ni modificado: reutiliza `GET /me`. Sin impacto en `docs/api.md` ni en `scripts/e2e-api.ps1`.

### Estándares que aplican

- `docs/frontend_conventions.md`: componentes con `.ts`, `.html` y `.css` separados, reutilizar servicios y componentes (puntos 3 y 7), estados de carga (punto 11).
- Contrato de la API: no aplica (sin endpoints nuevos); el servicio lee `GET /me` por `ApiHttpService`.
- Este change no define ni modifica estándares; la tabla de perfiles queda documentada en `design.md` y en el spec `home-dashboards`.

## Capabilities

### New Capabilities

Ninguna.

### Modified Capabilities

- `home-dashboards`: el requisito «Navegación global» pasa a definir los enlaces de la cabecera por perfil.

> **Depende de `fix-offer-apply-eligibility` (#36)** y, por él, de `add-moderation-notices-ui` (#14): los tres modifican «Navegación global». Este change parte del texto que dejan los otros dos y reemplaza la regla suelta de #36 («Mis postulaciones» oculta a las empresas) por la tabla de perfiles. Se archiva último.

## Impact

- Frontend: nuevo `core/auth/account-roles.service.ts`, nueva tabla y resolución de perfil en `core/layout/app-header/` (`nav-profiles.ts`), `app-header` (plantilla y componente), y se elimina `shared/ui/admin-link`. Sus specs se ajustan o se reemplazan.
- Sin cambios en el backend, la base de datos ni la documentación de la API.

## Configuración para producción

No requiere.

## Fuera de alcance

- **Bloquear rutas por rol** (por ejemplo, que un moderador no abra `/publish-offer`): sería una regla de acceso aparte y necesita decidir qué hace el servidor.
- **Unificar la navegación de las pantallas administrativas**, que hoy repiten cada una su propia cabecera (`/admin/*`). Se anota en `docs/TODO.md`.
- **Un dashboard distinto por rol** (métricas de moderación, por ejemplo): es `add-admin-metrics` (#28).
- **Reutilizar el servicio de roles en `ReporterAccountService`** (que consulta `GET /me` por su cuenta): se anota para un change posterior.
