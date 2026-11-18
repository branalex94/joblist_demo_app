/** Etiquetas estructuradas del perfil laboral: valores del backend (enums cerrados) y su texto en español. */
export type ExperienceRange = 'UNDER_1' | 'ONE_TO_THREE' | 'THREE_TO_FIVE' | 'OVER_FIVE';
export type SkillType =
  | 'FOOD_KITCHEN' | 'CONSTRUCTION' | 'CUSTOMER_SERVICE_SALES' | 'TRANSPORT_DELIVERY' | 'TECHNICAL_TRADES'
  | 'CARE_HOME' | 'ADMIN_ACCOUNTING' | 'BEAUTY' | 'SECURITY' | 'EDUCATION' | 'OTHER' | 'NONE';

export interface LabelOption<T extends string> { value: T; label: string; }

export const EXPERIENCE_RANGE_OPTIONS: readonly LabelOption<ExperienceRange>[] = [
  { value: 'UNDER_1', label: 'Menos de 1 año' },
  { value: 'ONE_TO_THREE', label: '1 a 3 años' },
  { value: 'THREE_TO_FIVE', label: '3 a 5 años' },
  { value: 'OVER_FIVE', label: 'Más de 5 años' },
];

export const SKILL_TYPE_OPTIONS: readonly LabelOption<SkillType>[] = [
  { value: 'FOOD_KITCHEN', label: 'Cocina y alimentos' },
  { value: 'CONSTRUCTION', label: 'Construcción y obras' },
  { value: 'CUSTOMER_SERVICE_SALES', label: 'Servicio al cliente y ventas' },
  { value: 'TRANSPORT_DELIVERY', label: 'Transporte y domicilios' },
  { value: 'TECHNICAL_TRADES', label: 'Oficios técnicos' },
  { value: 'CARE_HOME', label: 'Cuidado y hogar' },
  { value: 'ADMIN_ACCOUNTING', label: 'Administración y contabilidad' },
  { value: 'BEAUTY', label: 'Belleza' },
  { value: 'SECURITY', label: 'Seguridad' },
  { value: 'EDUCATION', label: 'Educación' },
  { value: 'OTHER', label: 'Otro' },
  { value: 'NONE', label: 'Sin habilidades destacadas' },
];

/** Valor exclusivo de los tipos de habilidad: no se combina con otro. */
export const NO_SKILLS: SkillType = 'NONE';
/** Máximo de tipos de habilidad por perfil. */
export const MAX_SKILL_TYPES = 3;

export const experienceRangeLabel = (value: ExperienceRange | null | undefined): string | null =>
  EXPERIENCE_RANGE_OPTIONS.find((option) => option.value === value)?.label ?? null;

export const skillTypeLabel = (value: SkillType): string =>
  SKILL_TYPE_OPTIONS.find((option) => option.value === value)?.label ?? value;
