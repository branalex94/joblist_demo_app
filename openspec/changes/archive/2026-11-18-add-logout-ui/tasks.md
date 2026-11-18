# Tasks

## 1. Componente de cierre de sesión

- [x] 1.1 Crear `LogoutButtonComponent` standalone en `frontend/src/app/shared/` que muestre "Cerrar sesión" solo si `SessionService.isAuthenticated()` es verdadero
- [x] 1.2 Al activarlo, llamar a `SessionService.logout()` y luego `router.navigateByUrl(DEFAULT_DESTINATION)`; ignorar nuevas activaciones y deshabilitar el botón mientras haya un cierre en curso
- [x] 1.3 Pruebas del componente: visible con sesión, oculto sin sesión, navega a `/offers` tras éxito, navega a `/offers` si `logout()` falla, no duplica la solicitud durante el cierre

## 2. Integración en la interfaz

- [x] 2.1 Agregar el componente a la cabecera de `account-page` y ajustar sus estilos
- [x] 2.2 Ajustar la prueba de `account-page` si depende de la estructura de la cabecera
- [x] 2.3 Verificar en prueba que, tras cerrar sesión, `authGuard` envía a `/login` al abrir una ruta protegida

## 3. Verificación

- [x] 3.1 Ejecutar la suite del frontend y el build sin errores
- [ ] 3.2 Comprobar manualmente: iniciar sesión, cerrar sesión desde `/account`, caer en `/offers`, y con el backend detenido repetir el cierre
