# Proposal

## Why

En la interfaz, los elementos que cambian aparecen o desaparecen de golpe («pop in»). Se notó al rechazar una verificación de empresa sin motivo: el borde rojo del campo y el aviso «Escribe el motivo del rechazo.» saltan a la vista en lugar de entrar con suavidad. Lo mismo ocurre con los mensajes de estado, las tarjetas que se retiran de una lista tras una decisión y la aparición de los estados de carga. Hoy la única animación del frontend es el spinner de `app-loading-state`. Unas transiciones breves y coherentes hacen que los cambios sean más fáciles de seguir y que la interfaz se sienta más cuidada, sin añadir funcionalidad.

## What Changes

- Definir una vez, y reutilizar, un conjunto pequeño de transiciones compartidas:
  - **Entrada suave de avisos y mensajes** (aviso de campo inválido, mensajes de estado, mensajes de éxito o error): aparición gradual con un leve desplazamiento, en lugar de aparecer de golpe.
  - **Transición del estado inválido de un campo:** el borde y el contorno cambian de color con una transición corta.
  - **Salida de elementos retirados de una lista** (por ejemplo la tarjeta de una solicitud ya decidida): desvanecimiento antes de desaparecer, para que la lista no «salte».
  - **Aparición de estados de carga y de contenido cargado,** sin parpadeos.
- Aplicarlas primero donde ya se observó el problema (`/admin/company-verifications`) y luego a las demás pantallas de administración y a los formularios de cuenta, publicación y autenticación, según el alcance que se decida.
- Respetar `prefers-reduced-motion: reduce`: con esa preferencia, los cambios son inmediatos o muy cortos. El spinner de `app-loading-state` ya sigue ese patrón y las animaciones nuevas lo siguen también.
- Duraciones y curvas definidas como variables de diseño (tokens) en un solo lugar, no repartidas por cada componente.
- **No cambia la API, el backend ni el comportamiento funcional.** Solo cambia cómo aparecen y desaparecen los elementos.

## Capabilities

### New Capabilities

- `ui-motion`: los cambios visibles de la interfaz (avisos, estados inválidos, elementos retirados de una lista y estados de carga) se presentan con transiciones breves y coherentes, y se reducen o se omiten cuando la persona prefiere menos movimiento.

### Modified Capabilities

Ninguna.

## Impact

### Estándares

- **Aplican:** `docs/frontend_conventions.md`, la guía de diseño y los tokens de estilo existentes, y la accesibilidad ya adoptada (`aria-invalid`, `role="alert"`, `prefers-reduced-motion` en el spinner).
- **Define:** una convención nueva, «las transiciones se declaran con tokens compartidos y respetan `prefers-reduced-motion`». Se documenta como requisito en el spec `ui-motion` y en `docs/frontend_conventions.md`.

### Endpoints

- Ninguno nuevo ni modificado: no afecta a `docs/api.md` ni a `scripts/e2e-api.ps1`, y cumple el contrato de la API sin cambios.

### Código

- **Frontend:** tokens de movimiento (duración y curva) en los estilos globales, estilos o utilidades compartidas para las transiciones, y su aplicación en `admin-company-verifications-page` y, después, en las demás pantallas. Las pruebas existentes no deben depender de la animación (por ejemplo, un elemento retirado debe estar fuera del DOM al terminar la transición o poder verificarse sin esperar).
- **Backend:** ninguno.

## Decisiones pendientes

- **Mecanismo:** transiciones y animaciones CSS puras, o `@angular/animations`. El proyecto usa Angular 18, donde `animate.enter` y `animate.leave` aún no existen, así que animar la salida de un elemento que Angular quita del DOM exige `@angular/animations` (una dependencia más) o retrasar la eliminación a mano con CSS.
- **Alcance de la primera entrega:** solo `/admin/company-verifications` y los avisos de campo, o todas las pantallas de administración y formularios.
- **Duraciones y curvas** concretas (por ejemplo 150 a 250 ms con una curva suave de salida) y si varían según el tipo de elemento.
- **Pruebas:** cómo verificar las transiciones sin hacer los specs lentos ni frágiles, y cómo comprobar el comportamiento con `prefers-reduced-motion`.
- **Orden:** sin dependencias duras. Conviene después de `add-admin-company-verification-ui`, donde se observó el caso, y antes de las pantallas nuevas de la Ola 3 en adelante, para que nazcan con las transiciones.
