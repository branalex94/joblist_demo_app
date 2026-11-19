/** Separa un valor escrito o pegado en el campo del número en `taxId` y dígito de verificación. */
export function splitTaxId(raw: string): { taxId: string; checkDigit: string | null } {
  const cleaned = raw.replace(/[\s.]/g, '');
  const dash = cleaned.lastIndexOf('-');
  if (dash < 0) {
    return { taxId: cleaned, checkDigit: null };
  }
  const checkDigit = cleaned.slice(dash + 1, dash + 2);
  return { taxId: cleaned.slice(0, dash).replace(/-/g, ''), checkDigit: checkDigit === '' ? null : checkDigit };
}

/** Muestra un NIT o RUT como `número-dígito`. */
export function formatTaxId(taxId: string, checkDigit: string): string {
  return `${taxId}-${checkDigit}`;
}
