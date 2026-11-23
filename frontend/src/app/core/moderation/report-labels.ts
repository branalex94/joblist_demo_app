/** Tipo de objetivo de un reporte. */
export type ReportTargetType = 'OFFER' | 'USER';

/** Categorías de reporte; cada una es válida solo para los objetivos de `REPORT_CATEGORIES_BY_TARGET`. */
export type ReportCategory =
  | 'SUSPICIOUS_OFFER'
  | 'FALSE_INFORMATION'
  | 'INAPPROPRIATE_CONTENT'
  | 'SCAM'
  | 'SPAM'
  | 'ILLEGAL'
  | 'IMPERSONATION'
  | 'HARASSMENT'
  | 'SUSPICIOUS_BEHAVIOR'
  | 'SCAM_ATTEMPT'
  | 'PRIVACY'
  | 'OTHER';

/** Categorías que acepta el backend para cada tipo de objetivo (spec `moderation`), en el orden en que se ofrecen. */
export const REPORT_CATEGORIES_BY_TARGET: Record<ReportTargetType, readonly ReportCategory[]> = {
  OFFER: [
    'SUSPICIOUS_OFFER',
    'FALSE_INFORMATION',
    'INAPPROPRIATE_CONTENT',
    'SCAM',
    'SPAM',
    'ILLEGAL',
    'PRIVACY',
    'OTHER',
  ],
  USER: ['IMPERSONATION', 'HARASSMENT', 'SUSPICIOUS_BEHAVIOR', 'SCAM_ATTEMPT', 'PRIVACY', 'OTHER'],
};

const CATEGORY_LABELS: Record<ReportCategory, string> = {
  SUSPICIOUS_OFFER: 'Oferta sospechosa',
  FALSE_INFORMATION: 'Información falsa',
  INAPPROPRIATE_CONTENT: 'Contenido inapropiado',
  SCAM: 'Posible estafa',
  SPAM: 'Spam',
  ILLEGAL: 'Contenido prohibido',
  IMPERSONATION: 'Suplantación',
  HARASSMENT: 'Acoso',
  SUSPICIOUS_BEHAVIOR: 'Comportamiento sospechoso',
  SCAM_ATTEMPT: 'Intento de estafa',
  PRIVACY: 'Datos personales',
  OTHER: 'Otro (indicar)',
};

const TARGET_LABELS: Record<ReportTargetType, string> = { OFFER: 'Oferta', USER: 'Usuario' };

/** Rótulo en español de una categoría de reporte. */
export function reportCategoryLabel(category: ReportCategory): string {
  return CATEGORY_LABELS[category] ?? category;
}

/** Rótulo en español del tipo de objetivo de un reporte. */
export function reportTargetLabel(type: ReportTargetType): string {
  return TARGET_LABELS[type] ?? type;
}
