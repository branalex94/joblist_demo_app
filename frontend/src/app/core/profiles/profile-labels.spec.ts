import {
  EXPERIENCE_RANGE_OPTIONS, MAX_SKILL_TYPES, NO_SKILLS, SKILL_TYPE_OPTIONS, experienceRangeLabel, skillTypeLabel,
} from './profile-labels';

describe('profile labels', () => {
  it('lists the four experience ranges of the backend with their Spanish text', () => {
    expect(EXPERIENCE_RANGE_OPTIONS.map((option) => [option.value, option.label])).toEqual([
      ['UNDER_1', 'Menos de 1 año'], ['ONE_TO_THREE', '1 a 3 años'],
      ['THREE_TO_FIVE', '3 a 5 años'], ['OVER_FIVE', 'Más de 5 años'],
    ]);
  });

  it('lists the twelve skill types of the backend with their Spanish text', () => {
    expect(SKILL_TYPE_OPTIONS.map((option) => [option.value, option.label])).toEqual([
      ['FOOD_KITCHEN', 'Cocina y alimentos'], ['CONSTRUCTION', 'Construcción y obras'],
      ['CUSTOMER_SERVICE_SALES', 'Servicio al cliente y ventas'], ['TRANSPORT_DELIVERY', 'Transporte y domicilios'],
      ['TECHNICAL_TRADES', 'Oficios técnicos'], ['CARE_HOME', 'Cuidado y hogar'],
      ['ADMIN_ACCOUNTING', 'Administración y contabilidad'], ['BEAUTY', 'Belleza'], ['SECURITY', 'Seguridad'],
      ['EDUCATION', 'Educación'], ['OTHER', 'Otro'], ['NONE', 'Sin habilidades destacadas'],
    ]);
  });

  it('exposes the exclusive value and the maximum', () => {
    expect(NO_SKILLS).toBe('NONE');
    expect(MAX_SKILL_TYPES).toBe(3);
  });

  it('translates a value and returns null for a missing range', () => {
    expect(experienceRangeLabel('OVER_FIVE')).toBe('Más de 5 años');
    expect(experienceRangeLabel(null)).toBeNull();
    expect(skillTypeLabel('BEAUTY')).toBe('Belleza');
  });
});
