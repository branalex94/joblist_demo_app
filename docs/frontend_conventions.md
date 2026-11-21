## Convenciones obligatorias del proyecto Angular

Antes de implementar cualquier funcionalidad:

1. Inspecciona la estructura existente del proyecto y revisa componentes similares para identificar las convenciones establecidas.
2. Respeta la arquitectura, las convenciones de nombres y la organización de carpetas existentes. No introduzcas una arquitectura nueva sin justificación.
3. Para componentes nuevos, utiliza archivos separados `.ts`, `.html` y `.scss`, salvo que el proyecto ya siga explícitamente otra convención o exista una razón concreta para apartarse de ella.
4. Organiza cada componente, servicio y funcionalidad en su carpeta correspondiente, siguiendo la estructura existente.
5. No concentres múltiples componentes, servicios o responsabilidades independientes en un solo archivo sin una justificación técnica clara.
6. No confundas las capacidades del framework con las convenciones del proyecto: que Angular permita templates inline o componentes standalone no significa que debas utilizarlos indiscriminadamente.
7. Reutiliza componentes, servicios, modelos y utilidades existentes antes de crear duplicados.
8. No realices refactorizaciones ni cambios arquitectónicos ajenos a la tarea solicitada.
9. Si una decisión arquitectónica importante no está clara, explica las alternativas y consulta antes de implementarla.
10. Al terminar, verifica los archivos creados o modificados, las importaciones, la compilación y la coherencia con la arquitectura existente.

11. En cada operación asíncrona, muestra un estado de carga o skeleton con texto contextual; deshabilita los campos y acciones afectados mientras la solicitud está en curso, conserva el contenido existente durante recargas cuando sea posible y presenta errores sin dejar la pantalla bloqueada. Expón el estado con `aria-busy` y `role="status"` cuando corresponda.

12. Todo indicador de carga o envío (`loading`, `saving`, `submitting`, etc.) se apaga con el operador `finalize()` de RxJS, que corre tanto si la solicitud termina con éxito como si falla. No lo apagues solo en `complete`: un observable que falla emite `error` y nunca `complete`, así que el indicador quedaría encendido y la pantalla bloqueada (por ejemplo, un botón «Guardando…» deshabilitado para siempre). Cada indicador tiene una prueba que simula una respuesta de error y comprueba que la acción vuelve a quedar disponible.

    ```ts
    this.saving.set(true);
    this.api.update(id, payload)
      .pipe(finalize(() => this.saving.set(false)))
      .subscribe({ next: (offer) => { … }, error: (failure: unknown) => { … } });
    ```

13. Los errores de un formulario se muestran donde la persona está mirando, nunca solo en la parte superior de la pantalla:
    - **Error de un campo:** se muestra debajo de ese campo. Incluye las validaciones del propio formulario (también las que comparan campos, como un rango mínimo y máximo, que se validan antes de enviar), los `details` de un 400 de validación (`ApiFailure.fieldMessage(field)`) y los `code` del backend que corresponden a un campo concreto (por ejemplo `SALARY_RANGE_INVALID` junto a los campos de salario).
    - **Error general** (red, permisos, conflicto o cualquier `code` que no corresponda a un campo): se muestra junto al botón de envío, inmediatamente encima de él.
    - Los mensajes de error usan `role="alert"` y el de éxito del envío se muestra en el mismo lugar que el error general.

Prioridad: mantener la consistencia y la mantenibilidad del proyecto por encima de minimizar la cantidad de archivos o escribir la menor cantidad de código posible.
