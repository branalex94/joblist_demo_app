import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Mensaje del rango salarial inválido, el mismo que devuelve el backend con `SALARY_RANGE_INVALID`. */
export const SALARY_RANGE_MESSAGE = 'El salario mínimo no puede superar al máximo.';

/**
 * Validador de grupo: marca `salaryRange` cuando el salario mínimo supera al máximo. Solo compara si ambos
 * campos tienen un número; `''`, `null` y `undefined` cuentan como vacío (un `input type="number"` borrado
 * entrega `null` aunque el control se haya iniciado con `''`).
 */
export function salaryRangeValidator(minKey = 'salaryMin', maxKey = 'salaryMax'): ValidatorFn {
  return (group: AbstractControl): ValidationErrors | null => {
    const min = toNumber(group.get(minKey)?.value);
    const max = toNumber(group.get(maxKey)?.value);
    return min !== null && max !== null && min > max ? { salaryRange: true } : null;
  };
}

function toNumber(value: unknown): number | null {
  if (value === '' || value === null || value === undefined) return null;
  const number = Number(value);
  return Number.isFinite(number) ? number : null;
}
