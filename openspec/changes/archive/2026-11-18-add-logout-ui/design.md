# Design

## Context

`SessionService.logout()` ya revoca el refresh token vía `POST /api/auth/logout`, tolera el fallo del backend (`catchError`) y limpia la sesión local (`finalize`); también cubre el caso sin refresh token. Solo falta la interfaz. No existe layout global: cada página define su propia cabecera (`<header>` en `account-page`, `offers-page`, etc.) y `app.component` solo contiene `<router-outlet />`. `add-public-and-user-dashboards` creará ese layout y recibirá el botón. El destino por defecto está en `DEFAULT_DESTINATION` (`/offers`).

## Goals / Non-Goals

**Goals:**
- Un componente reutilizable de cierre de sesión que luego pueda moverse al layout sin cambios.
- Colocarlo ya en las cabeceras de las páginas de una persona autenticada, empezando por `account-page`.

**Non-Goals:**
- Crear el layout global o la navegación (pertenece a `add-public-and-user-dashboards`).
- Cambiar el backend o `SessionService.logout()`.
- Confirmación previa ni cierre en todos los dispositivos.

## Decisions

- **Componente standalone `LogoutButtonComponent` en `shared/`**, que inyecta `SessionService` y `Router`, y renderiza el botón solo si `session.isAuthenticated()` es verdadero. Alternativa: botón en cada página con lógica repetida; descartada por duplicación y porque el layout futuro tendría que reescribirla.
- **Destino con `DEFAULT_DESTINATION`**, no `/`: la raíz sigue mostrando la guía de diseño. Cuando el cambio de dashboards actualice la constante, el cierre la seguirá.
- **Navegar tras completar `logout()`** (éxito o error ya absorbido) con `router.navigateByUrl`; un indicador `busy` deshabilita el botón durante el cierre para evitar solicitudes duplicadas.
- **Ubicación inicial**: cabecera de `account-page`. Es lo mínimo que exige la propuesta; se añade a otras cabeceras solo si es una línea por página, sin tocar su lógica.

## Risks / Trade-offs

- [Botón duplicado cuando llegue el layout] → el componente es único; el cambio de dashboards retira las instancias por página.
- [Otras pestañas conservan el access token en memoria] → fuera de alcance; el token de acceso es de corta duración y el refresh queda revocado.
- [Refresh token en `sessionStorage` no se borra si la pestaña se cierra sin pulsar el botón] → comportamiento existente, no cambia.
