# Tasks

## 1. Servicio de administración

- [ ] 1.1 `AdminApiService.suspendAccount(id, reason, suspendedUntil = null)` envía `suspendedUntil` en el cuerpo de `PATCH /admin/accounts/{id}/suspension`; verificar en `admin-api.service.spec.ts` con una prueba sin fecha (cuerpo con `suspendedUntil: null`) y otra con fecha ISO.

## 2. Diálogo de suspender

- [ ] 2.1 En `admin-users-page`, agregar la señal `duration` (reiniciada a «Permanente» en cada `suspend()`), el `<ng-template #durationFields let-busy="busy">` con el selector «Duración» (permanente, 1, 7 y 30 días) en el nivel superior de la plantilla, y pasarlo como `body`; verificar en el spec que el diálogo lo ofrece con «Permanente» elegida y sin fecha libre.
- [ ] 2.2 `run` calcula `suspendedUntil` al confirmar (ahora más N×24 h en ISO-8601 UTC, o `null` si es permanente) y `successMessage` dice «de forma permanente» o «por N días» (singular «por 1 día»); verificar con pruebas de «7 días» (el cuerpo trae la fecha esperada con un reloj fijo), «permanente» (`null`), «la duración se calcula al confirmar» (el reloj avanza entre abrir y confirmar) y los tres toasts.
- [ ] 2.3 Conservar la duración y el motivo tras un error del servidor, deshabilitar el selector mientras se envía y no arrastrar la duración a otra cuenta; verificar con pruebas de `LAST_ACTIVE_ADMIN` (diálogo abierto con motivo y duración conservados, la acción vuelve a estar disponible por `finalize()`), de envío en curso y de «30 días» cancelado y reabierto en otra cuenta.

## 3. Listado de cuentas

- [ ] 3.1 Mostrar bajo el motivo actual «Suspendida hasta {{ fecha | date: 'medium' }}» o «Suspensión permanente» solo en cuentas `SUSPENDED`, con la cuenta reemplazada por la respuesta del servidor tras suspender; verificar con pruebas de suspensión temporal, permanente, cuenta activa sin información de suspensión y fila actualizada tras suspender sin recargar.
- [ ] 3.2 Formatear los archivos tocados con `npm run format` (en `frontend`) y verificar que `npm run format:check` y `npm run check:feedback` pasan.

## 4. Documentación y verificación

- [ ] 4.1 Actualizar `docs/orden-de-implementacion.md` (estado del #16 y su duda resuelta: duraciones predefinidas) y comprobar que `docs/api.md` ya documenta `suspendedUntil` en `PATCH /admin/accounts/{id}/suspension`; verificar con `grep` que no queda la «duda abierta» sin resolver.
- [ ] 4.2 Ejecutar la suite del frontend (`ng test` sin pruebas omitidas, con `check:feedback` en `pretest`), `ng build` y `npm run format:check` sin errores ni archivos pendientes; la suite del backend no cambia.
- [ ] 4.3 Recorrido manual en el navegador con el backend: suspender por 1 día y de forma permanente, ver «Suspendida hasta» y «Suspensión permanente», restaurar, y comprobar foco atrapado, Escape y retorno del foco a la fila.
