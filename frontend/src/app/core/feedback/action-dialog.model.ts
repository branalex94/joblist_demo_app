import { Signal, TemplateRef } from '@angular/core';
import { Observable } from 'rxjs';

/** El motivo que pide el diálogo; sin él, el diálogo es una confirmación. */
export interface ActionDialogReason {
  /** La etiqueta del campo, por ejemplo «Motivo de la advertencia». */
  label: string;
  /**
   * Obligatorio u opcional. Una señal permite que dependa de un campo propio de la acción: reportar exige la
   * explicación solo con la categoría «Otro (indicar)».
   */
  required: boolean | Signal<boolean>;
  /** El máximo de caracteres que acepta el servidor para esta acción. */
  maxLength: number;
  /** El error bajo el campo cuando es obligatorio y está vacío, por ejemplo «Escribe el motivo de la advertencia.». */
  missingMessage: string;
}

/** Lo que el diálogo entrega a la plantilla de los campos propios de la acción: se enlaza con `let-busy="busy"`. */
export interface ActionDialogBodyContext {
  /** Hay un envío en curso: los campos propios deben deshabilitarse. */
  busy: Signal<boolean>;
}

/**
 * Cómo se pide, se confirma y se ejecuta una acción sobre un registro. El diálogo es dueño del envío, del error, del
 * cierre bloqueado, del foco y del toast; la pantalla solo describe la acción y recibe el resultado.
 */
export interface ActionDialogConfig<T> {
  /** La acción y el registro, por ejemplo «Advertir a Ana Torres». */
  title: string;
  /** La consecuencia, en una línea. */
  description?: string;
  /** El botón de la acción, por ejemplo «Advertir». */
  confirmLabel: string;
  /** `danger` para una acción destructiva (suspender, revocar, rechazar, cerrar). */
  tone?: 'default' | 'danger';
  reason?: ActionDialogReason;
  /** Los campos propios de la acción, declarados por la pantalla para enlazarlos a sus propias señales. */
  body?: TemplateRef<ActionDialogBodyContext>;
  /** Si es falsa, el botón de la acción queda deshabilitado (los campos propios no son válidos). */
  canConfirm?: Signal<boolean>;
  /** La operación; `reason` llega recortado y vacío si el motivo es opcional y no se escribió. */
  run: (input: { reason: string }) => Observable<T>;
  /** El texto del toast que informa el éxito. */
  successMessage: (result: T) => string;
  /** A dónde va el foco si el control que abrió el diálogo ya no existe al cerrarse. */
  returnFocus?: () => HTMLElement | null;
}

/** El mensaje cuando la operación falla sin una respuesta del servidor. */
export const GENERIC_ACTION_ERROR = 'No fue posible completar la acción. Intenta de nuevo.';
