import {
  REPORT_CATEGORIES_BY_TARGET,
  ReportCategory,
  ReportTargetType,
  reportCategoryLabel,
  reportTargetLabel,
} from './report-labels';

describe('report labels', () => {
  const targets: ReportTargetType[] = ['OFFER', 'USER'];

  it('offers the categories defined for publications', () => {
    expect([...REPORT_CATEGORIES_BY_TARGET.OFFER]).toEqual([
      'SUSPICIOUS_OFFER',
      'FALSE_INFORMATION',
      'INAPPROPRIATE_CONTENT',
      'SCAM',
      'SPAM',
      'ILLEGAL',
      'PRIVACY',
      'OTHER',
    ]);
  });

  it('offers the categories defined for users, without the publication-only ones', () => {
    expect([...REPORT_CATEGORIES_BY_TARGET.USER]).toEqual([
      'IMPERSONATION',
      'HARASSMENT',
      'SUSPICIOUS_BEHAVIOR',
      'SCAM_ATTEMPT',
      'PRIVACY',
      'OTHER',
    ]);
    expect(REPORT_CATEGORIES_BY_TARGET.USER).not.toContain('ILLEGAL' as ReportCategory);
    expect(REPORT_CATEGORIES_BY_TARGET.USER).not.toContain('SPAM' as ReportCategory);
  });

  it('has a Spanish label for every category of every target, never the technical identifier', () => {
    for (const target of targets) {
      for (const category of REPORT_CATEGORIES_BY_TARGET[target]) {
        const label = reportCategoryLabel(category);
        expect(label.trim().length).withContext(category).toBeGreaterThan(0);
        expect(label).withContext(category).not.toBe(category);
        expect(label).withContext(category).not.toMatch(/^[A-Z_]+$/);
      }
    }
  });

  it('labels the examples shown in the moderation panel', () => {
    expect(reportCategoryLabel('FALSE_INFORMATION')).toBe('Información falsa');
    expect(reportCategoryLabel('IMPERSONATION')).toBe('Suplantación');
    expect(reportCategoryLabel('OTHER')).toBe('Otro (indicar)');
    expect(reportTargetLabel('OFFER')).toBe('Oferta');
    expect(reportTargetLabel('USER')).toBe('Usuario');
  });
});
