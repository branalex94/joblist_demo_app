import assert from 'node:assert/strict';
import { mkdirSync, mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { afterEach, beforeEach, describe, it } from 'node:test';
import { COVERED_SCREENS, EXCEPTIONS, checkScreens, findViolations } from './check-action-feedback.mjs';

describe('findViolations', () => {
  it('flags a textarea in a template with its line', () => {
    const source = '<main>\n  <label>Motivo\n    <textarea rows="2"></textarea>\n  </label>\n</main>';
    const violations = findViolations(source, 'template');
    assert.deepEqual(violations.map((v) => [v.line, v.rule]), [[3, 'textarea-outside-dialog']]);
  });

  it('accepts a template with other form fields and no textarea', () => {
    const source = '<form><input name="name" /><select></select></form>\n<app-error-state [message]="loadError()!" />';
    assert.deepEqual(findViolations(source, 'template'), []);
  });

  it('flags a fixed result signal of any of the four names', () => {
    for (const name of ['message', 'success', 'formMessage', 'reasonError']) {
      const violations = findViolations(`  readonly ${name} = signal('');`, 'component');
      assert.deepEqual(violations.map((v) => v.rule), ['fixed-result-signal'], name);
    }
  });

  it('flags the names the personal screens used: successMessage and outcome', () => {
    for (const name of ['successMessage', 'outcome']) {
      const violations = findViolations(`  readonly ${name} = signal<string | null>(null);`, 'component');
      assert.deepEqual(violations.map((v) => v.rule), ['fixed-result-signal'], name);
    }
  });

  it('does not flag the resend notice nor the marker of a report, which stay on the screen', () => {
    const source = [
      'readonly resendNotice = signal<string | null>(null);',
      "readonly reported = signal<'sent' | 'existing' | null>(null);",
      'readonly saved = signal(false);',
    ].join('\n');
    assert.deepEqual(findViolations(source, 'component'), []);
  });

  it('flags a typed signal too', () => {
    const violations = findViolations('  readonly success = signal<string | null>(null);', 'component');
    assert.equal(violations.length, 1);
  });

  it('accepts what stays on the screen: the load error and a loading indicator', () => {
    const source = "readonly loadError = signal<string | null>(null);\nreadonly loading = signal(true);\nreadonly formError = signal('');";
    assert.deepEqual(findViolations(source, 'component'), []);
  });

  it('flags window.prompt and window.confirm', () => {
    const source = "const a = window.prompt('Nuevo nombre');\nconst b = window.confirm('¿Seguro?');";
    assert.deepEqual(findViolations(source, 'component').map((v) => [v.line, v.rule]), [[1, 'browser-dialog'], [2, 'browser-dialog']]);
  });

  it('ignores comments that explain the old pattern', () => {
    const source = '/** Ya no hay una señal message: el resultado lo informa un toast. */\n// window.prompt ya no se usa\n * readonly success = signal(null)';
    assert.deepEqual(findViolations(source, 'component'), []);
  });

  it('does not apply the component rules to a template nor the template rule to a component', () => {
    assert.deepEqual(findViolations("readonly message = signal('');", 'template'), []);
    assert.deepEqual(findViolations('<textarea></textarea>', 'component'), []);
  });
});

describe('checkScreens', () => {
  let root;
  const write = (screen, name, content) => {
    mkdirSync(join(root, screen), { recursive: true });
    writeFileSync(join(root, screen, name), content);
  };

  beforeEach(() => {
    root = mkdtempSync(join(tmpdir(), 'action-feedback-'));
  });
  afterEach(() => rmSync(root, { recursive: true, force: true }));

  it('passes a covered screen that uses the dialog and the toast', () => {
    write('good', 'good.component.html', '<h1>Cuentas</h1>');
    write('good', 'good.component.ts', 'readonly loadError = signal<string | null>(null);');
    assert.deepEqual(checkScreens({ appRoot: root, screens: ['good'] }), []);
  });

  it('fails a covered screen with its file and line', () => {
    write('bad', 'bad.component.html', '<h1>x</h1>\n<textarea></textarea>');
    write('bad', 'bad.component.ts', "readonly message = signal('');");
    const violations = checkScreens({ appRoot: root, screens: ['bad'] });
    assert.deepEqual(violations.map((v) => [v.file, v.line, v.rule]), [
      ['bad/bad.component.html', 2, 'textarea-outside-dialog'],
      ['bad/bad.component.ts', 1, 'fixed-result-signal'],
    ]);
  });

  it('does not check a screen outside the list', () => {
    write('outside', 'outside.component.html', '<textarea></textarea>');
    write('good', 'good.component.html', '<h1>x</h1>');
    assert.deepEqual(checkScreens({ appRoot: root, screens: ['good'] }), []);
  });

  it('does not check the spec files of a covered screen', () => {
    write('good', 'good.component.html', '<h1>x</h1>');
    write('good', 'good.component.spec.ts', "expect(page.message()).toBe('x'); readonly message = signal('');");
    assert.deepEqual(checkScreens({ appRoot: root, screens: ['good'] }), []);
  });

  it('allows a declared exception for that file and rule only', () => {
    write('bad', 'bad.component.html', '<textarea></textarea>');
    write('bad', 'bad.component.ts', "readonly message = signal('');");
    const exceptions = [{ file: 'bad/bad.component.html', rule: 'textarea-outside-dialog', reason: 'prueba' }];
    const violations = checkScreens({ appRoot: root, screens: ['bad'], exceptions });
    assert.deepEqual(violations.map((v) => v.rule), ['fixed-result-signal']);
  });

  it('reports a covered screen that does not exist, so the list cannot go stale', () => {
    const violations = checkScreens({ appRoot: root, screens: ['gone'] });
    assert.deepEqual(violations.map((v) => [v.file, v.rule]), [['gone', 'missing-screen']]);
  });

  it('lets a declared exception through for its rule only, and keeps checking the other rules of the file', () => {
    write('form', 'form.component.html', '<textarea></textarea>');
    write('form', 'form.component.ts', "readonly successMessage = signal('');");
    const exceptions = [{ file: 'form/form.component.html', rule: 'textarea-outside-dialog', reason: 'contenido' }];

    const violations = checkScreens({ appRoot: root, screens: ['form'], exceptions });

    assert.deepEqual(violations.map((v) => [v.file, v.rule]), [['form/form.component.ts', 'fixed-result-signal']]);
  });

  it('fails a new covered screen that has a textarea and no exception', () => {
    write('new-screen', 'new-screen.component.html', '<label>Motivo<textarea></textarea></label>');

    const violations = checkScreens({ appRoot: root, screens: ['new-screen'], exceptions: [] });

    assert.deepEqual(violations.map((v) => v.rule), ['textarea-outside-dialog']);
  });
});

describe('the real list', () => {
  it('covers the moderation and the personal screens', () => {
    for (const screen of [
      'features/admin/pages/users', 'features/admin/pages/reports', 'features/admin/pages/offers',
      'features/admin/pages/company-verifications', 'features/admin/pages/categories',
      'features/offers/pages/my-offers', 'features/applications/pages/employer-applications', 'shared/ui/report-action',
      'features/auth/pages/account', 'features/auth/pages/company-verification', 'features/auth/pages/register',
      'features/offers/pages/publish-offer', 'features/profiles/pages/job-seeker-profile',
    ]) {
      assert.ok(COVERED_SCREENS.includes(screen), screen);
    }
  });

  it('gives a reason to every exception', () => {
    for (const exception of EXCEPTIONS) {
      assert.ok(exception.file && exception.rule && exception.reason.length > 10, exception.file);
    }
  });
});
