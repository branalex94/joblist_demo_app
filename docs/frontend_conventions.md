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

14. Las acciones sobre una fila de un listado o sobre un registro concreto (advertir, suspender, restaurar, aprobar, rechazar, ocultar, cerrar, revocar, reportar) se piden y se confirman en un **diálogo modal** y su resultado se informa con un **toast**. No se piden con un `textarea` compartido de la página, ni con una confirmación inline dentro de la tarjeta, ni con un formulario inline. El comportamiento está especificado en el spec `action-feedback` y se usa así:

    ```ts
    this.dialogs
      .open({
        title: `Advertir a ${account.fullName}`,
        description: 'La persona recibirá un aviso con este motivo.',
        confirmLabel: 'Advertir',
        reason: { label: 'Motivo de la advertencia', required: true, maxLength: 1000, missingMessage: 'Escribe el motivo de la advertencia.' },
        run: ({ reason }) => this.api.warnAccount(account.id, reason),
        successMessage: () => `Se advirtió a ${account.fullName}.`,
        returnFocus: () => this.firstButtonOfRow(account.id),
      })
      .subscribe((result) => { /* aplica el resultado a la lista */ });
    ```

    - **El diálogo** (`ActionDialogService.open`) nombra la acción y el registro, explica la consecuencia en una línea, pide el motivo en su propio campo (obligatorio u opcional, con su máximo) y ofrece «Cancelar» y el botón de la acción. Nace sin texto y descarta el motivo al cerrarse. Los campos propios de la acción (una fecha, una categoría) se pasan como un `TemplateRef` que declara la pantalla, para enlazarlos a sus propias señales, y `canConfirm` indica si son válidos. Una confirmación sin motivo es la misma configuración sin `reason`.
    - **Lo difícil lo resuelve el diálogo, no la pantalla:** apaga «Enviando…» con `finalize()` (punto 12), bloquea Escape y «Cancelar» mientras se envía, conserva lo escrito si la operación falla y solo se cierra al tener éxito. La pantalla no lleva estado de «acción en curso».
    - **Los errores** siguen el punto 13 y viven dentro del diálogo: el error del campo bajo el campo y el error de la operación junto a los botones, con `role="alert"`.
    - **El foco:** el diálogo da el foco inicial al campo del motivo (o a «Cancelar» si no hay campo) y al cerrarse lo devuelve al control que lo abrió. Si ese control ya no existe (la acción cambió los botones de la fila o la quitó del listado) pasa a lo que devuelva `returnFocus` y, a falta de él, al `h1` de la pantalla.
    - **El toast** (`ToastService`) informa el resultado de una operación: el éxito se anuncia con `role="status"` y se cierra solo, el fallo de una acción sin diálogo con `role="alert"` y se queda hasta que la persona lo cierra. Su contenedor está en la raíz de la aplicación, fuera del layout, y sobrevive a una navegación. No roba el foco ni reemplaza los errores de campo.
    - **Qué se queda en la pantalla:** el error de carga de un listado, los estados de carga, los errores de campo, el contenido persistente (por ejemplo el estado de una solicitud) y los mensajes que explican por qué la persona está allí o que traen instrucciones que debe poder releer.
    - **Cuándo no se usa un diálogo:** una acción reversible y sin consecuencias (marcar un aviso como leído) es un clic directo, con un toast si hace falta informarla.
    - Los formularios de página completa (publicar una oferta, mi cuenta, el perfil laboral) siguen el punto 13 hasta que `unify-action-feedback` migre su mensaje de resultado al toast. Hasta entonces, una pantalla nueva no amplía el patrón anterior (`openspec/config.yaml`).

Prioridad: mantener la consistencia y la mantenibilidad del proyecto por encima de minimizar la cantidad de archivos o escribir la menor cantidad de código posible.
