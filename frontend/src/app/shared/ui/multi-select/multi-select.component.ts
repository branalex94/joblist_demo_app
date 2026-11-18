import { ChangeDetectionStrategy, Component, ElementRef, EventEmitter, HostListener, Input, Output, inject, signal } from '@angular/core';

export interface MultiSelectOption { value: string; label: string; }

let nextId = 0;

/**
 * Selector desplegable de selección múltiple: un botón con el resumen que abre un panel de casillas.
 * Con `max` limita cuántas opciones se pueden marcar; con `exclusiveValue`, marcar ese valor desmarca los demás
 * y marcar cualquier otro lo desmarca (el valor exclusivo siempre se puede marcar, porque reemplaza a los demás).
 */
@Component({
  selector: 'app-multi-select',
  standalone: true,
  templateUrl: './multi-select.component.html',
  styleUrl: './multi-select.component.css',
  changeDetection: ChangeDetectionStrategy.OnPush,
})
export class MultiSelectComponent {
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef);
  readonly id = `multi-select-${nextId++}`;
  readonly open = signal(false);

  @Input({ required: true }) label = '';
  @Input() options: readonly MultiSelectOption[] = [];
  @Input() selected: readonly string[] = [];
  @Input() max?: number;
  @Input() exclusiveValue?: string;
  @Input() disabled = false;
  /** Texto del resumen cuando no hay nada marcado. */
  @Input() emptyText = 'Todos';
  @Output() selectedChange = new EventEmitter<string[]>();

  get summary(): string {
    const count = this.selected.length;
    if (count === 0) return this.emptyText;
    return count === 1 ? '1 seleccionado' : `${count} seleccionados`;
  }

  isSelected(value: string): boolean { return this.selected.includes(value); }

  /** Con el máximo alcanzado, las opciones sin marcar quedan deshabilitadas (salvo el valor exclusivo). */
  isLocked(value: string): boolean {
    return this.max !== undefined && this.selected.length >= this.max
      && !this.isSelected(value) && value !== this.exclusiveValue;
  }

  toggleOpen(): void { if (!this.disabled) this.open.update((value) => !value); }

  change(value: string, checked: boolean): void {
    let next: string[];
    if (!checked) {
      next = this.selected.filter((item) => item !== value);
    } else if (value === this.exclusiveValue) {
      next = [value];
    } else {
      next = [...this.selected.filter((item) => item !== this.exclusiveValue), value];
      if (this.max !== undefined && next.length > this.max) return;
    }
    this.selectedChange.emit(this.inOptionOrder(next));
  }

  @HostListener('keydown.escape')
  close(): void {
    if (!this.open()) return;
    this.open.set(false);
    this.host.nativeElement.querySelector<HTMLButtonElement>('button.trigger')?.focus();
  }

  @HostListener('document:click', ['$event'])
  closeOnOutsideClick(event: Event): void {
    if (this.open() && !this.host.nativeElement.contains(event.target as Node)) this.open.set(false);
  }

  /** Cierra el panel cuando el foco sale del componente (navegación con Tab). */
  @HostListener('focusout', ['$event'])
  closeOnFocusLeave(event: FocusEvent): void {
    const next = event.relatedTarget as Node | null;
    if (this.open() && next && !this.host.nativeElement.contains(next)) this.open.set(false);
  }

  private inOptionOrder(values: string[]): string[] {
    return this.options.map((option) => option.value).filter((value) => values.includes(value));
  }
}
