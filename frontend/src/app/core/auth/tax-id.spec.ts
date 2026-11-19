import { formatTaxId, splitTaxId } from './tax-id';

describe('tax id helpers', () => {
  it('splits a pasted value with separators', () => {
    expect(splitTaxId('900.123.456-7')).toEqual({ taxId: '900123456', checkDigit: '7' });
    expect(splitTaxId('900123456-7')).toEqual({ taxId: '900123456', checkDigit: '7' });
    expect(splitTaxId(' 900 123 456 - 7 ')).toEqual({ taxId: '900123456', checkDigit: '7' });
  });

  it('keeps a number without a check digit as is', () => {
    expect(splitTaxId('900123456')).toEqual({ taxId: '900123456', checkDigit: null });
    expect(splitTaxId('900.123.456')).toEqual({ taxId: '900123456', checkDigit: null });
  });

  it('does not hide letters so the validator can flag them', () => {
    expect(splitTaxId('ABC123')).toEqual({ taxId: 'ABC123', checkDigit: null });
  });

  it('leaves the check digit empty after a trailing dash', () => {
    expect(splitTaxId('900123456-')).toEqual({ taxId: '900123456', checkDigit: null });
  });

  it('formats number and check digit', () => {
    expect(formatTaxId('900123456', '7')).toBe('900123456-7');
  });
});
