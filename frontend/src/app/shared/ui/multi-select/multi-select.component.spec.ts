import { Component } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MultiSelectComponent, MultiSelectOption } from './multi-select.component';

const OPTIONS: MultiSelectOption[] = [
  { value: 'A', label: 'Opción A' }, { value: 'B', label: 'Opción B' },
  { value: 'C', label: 'Opción C' }, { value: 'D', label: 'Opción D' }, { value: 'NONE', label: 'Ninguna' },
];

@Component({
  standalone: true, imports: [MultiSelectComponent],
  template: `<app-multi-select label="Tipo" [options]="options" [selected]="selected" [max]="max"
    [exclusiveValue]="exclusive" [disabled]="disabled" (selectedChange)="selected = $event" />`,
})
class HostComponent {
  options = OPTIONS; selected: string[] = []; max?: number; exclusive?: string; disabled = false;
}

describe('MultiSelectComponent', () => {
  let fixture: ComponentFixture<HostComponent>;
  let host: HostComponent;
  const root = () => fixture.nativeElement as HTMLElement;
  const trigger = () => root().querySelector('button.trigger') as HTMLButtonElement;
  const boxes = () => Array.from(root().querySelectorAll<HTMLInputElement>('input[type="checkbox"]'));
  const box = (value: string) => boxes().find((item) => item.value === value)!;
  const click = (value: string) => { box(value).click(); fixture.detectChanges(); };
  const openPanel = () => { trigger().click(); fixture.detectChanges(); };

  beforeEach(() => {
    TestBed.configureTestingModule({ imports: [HostComponent] });
    fixture = TestBed.createComponent(HostComponent);
    host = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('starts closed with the label, the "Todos" summary and the ARIA attributes', () => {
    expect(root().textContent).toContain('Tipo');
    expect(trigger().textContent).toContain('Todos');
    expect(trigger().getAttribute('aria-expanded')).toBe('false');
    expect(trigger().getAttribute('aria-haspopup')).toBe('true');
    expect(boxes().length).toBe(0);
  });

  it('opens the panel with all the options unchecked', () => {
    openPanel();

    expect(trigger().getAttribute('aria-expanded')).toBe('true');
    expect(boxes().map((item) => item.value)).toEqual(['A', 'B', 'C', 'D', 'NONE']);
    expect(boxes().every((item) => !item.checked)).toBe(true);
  });

  it('checks and unchecks options and summarises how many are selected', () => {
    openPanel();

    click('A'); click('C');
    expect(host.selected).toEqual(['A', 'C']);
    expect(trigger().textContent).toContain('2 seleccionados');

    click('A');
    expect(host.selected).toEqual(['C']);
    expect(trigger().textContent).toContain('1 seleccionado');

    click('C');
    expect(host.selected).toEqual([]);
    expect(trigger().textContent).toContain('Todos');
  });

  it('emits the selection in the order of the options', () => {
    openPanel();
    click('C'); click('A');

    expect(host.selected).toEqual(['A', 'C']);
  });

  it('disables the unchecked options once max is reached and frees them when one is unchecked', () => {
    host.max = 2; fixture.detectChanges();
    openPanel();
    click('A'); click('B');

    expect(box('C').disabled).toBe(true);
    expect(box('A').disabled).toBe(false);

    click('A');
    expect(box('C').disabled).toBe(false);
  });

  it('exclusive value unchecks the others and is unchecked by any other option', () => {
    host.exclusive = 'NONE'; fixture.detectChanges();
    openPanel();
    click('A'); click('B');

    click('NONE');
    expect(host.selected).toEqual(['NONE']);

    click('B');
    expect(host.selected).toEqual(['B']);
  });

  it('keeps the exclusive value selectable when max is reached', () => {
    host.max = 1; host.exclusive = 'NONE'; fixture.detectChanges();
    openPanel();
    click('A');

    expect(box('NONE').disabled).toBe(false);
    click('NONE');
    expect(host.selected).toEqual(['NONE']);
  });

  it('does not open when disabled', () => {
    host.disabled = true; fixture.detectChanges();

    expect(trigger().disabled).toBe(true);
    trigger().click(); fixture.detectChanges();
    expect(boxes().length).toBe(0);
  });

  it('closes with Escape and returns the focus to the button', () => {
    openPanel();

    root().querySelector('app-multi-select')!.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape', bubbles: true }));
    fixture.detectChanges();

    expect(trigger().getAttribute('aria-expanded')).toBe('false');
    expect(boxes().length).toBe(0);
    expect(document.activeElement).toBe(trigger());
  });

  it('closes when clicking outside but not when clicking inside', () => {
    openPanel();

    box('A').dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(trigger().getAttribute('aria-expanded')).toBe('true');

    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();
    expect(trigger().getAttribute('aria-expanded')).toBe('false');
  });
});
