import { FormControl, FormGroup } from '@angular/forms';
import { salaryRangeValidator } from './salary-range.validator';

describe('salaryRangeValidator', () => {
  const group = (salaryMin: unknown, salaryMax: unknown) =>
    new FormGroup({ salaryMin: new FormControl(salaryMin), salaryMax: new FormControl(salaryMax) }, { validators: salaryRangeValidator() });

  it('rejects a minimum greater than the maximum', () => {
    expect(group('2000000', '1500000').errors).toEqual({ salaryRange: true });
    expect(group(2000000, 1500000).errors).toEqual({ salaryRange: true });
  });

  it('accepts a minimum lower than or equal to the maximum', () => {
    expect(group('1300000', '1600000').errors).toBeNull();
    expect(group(1500000, 1500000).errors).toBeNull();
  });

  it('does not compare when only one salary or none is given', () => {
    expect(group('2000000', '').errors).toBeNull();
    expect(group('', '1500000').errors).toBeNull();
    expect(group('', '').errors).toBeNull();
  });

  it('treats the null of a cleared number input as empty', () => {
    expect(group(2000000, null).errors).toBeNull();
    expect(group(null, 1500000).errors).toBeNull();
    expect(group(undefined, undefined).errors).toBeNull();
  });

  it('updates when one of the salaries changes', () => {
    const form = group('2000000', '1500000');

    form.controls.salaryMin.setValue('1000000');

    expect(form.errors).toBeNull();
  });
});
