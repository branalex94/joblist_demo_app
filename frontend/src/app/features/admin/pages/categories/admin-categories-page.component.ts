import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, TemplateRef, ViewChild, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { finalize } from 'rxjs';
import { AdminApiService, AdminCategory } from '../../../../core/admin/admin-api.service';
import { ActionDialogBodyContext } from '../../../../core/feedback/action-dialog.model';
import { ActionDialogService } from '../../../../core/feedback/action-dialog.service';
import { ToastService } from '../../../../core/feedback/toast.service';
import { ApiFailure } from '../../../../core/http/api-failure';
import { ErrorStateComponent } from '../../../../shared/ui/request-state/error-state.component';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

/** El máximo del nombre de una categoría. */
export const MAX_CATEGORY_NAME_LENGTH = 80;

const byName = (a: AdminCategory, b: AdminCategory) => a.name.localeCompare(b.name);

@Component({
  selector: 'app-admin-categories-page',
  standalone: true,
  imports: [LogoutButtonComponent, FormsModule, RouterLink, ErrorStateComponent, LoadingStateComponent],
  templateUrl: './admin-categories-page.component.html',
  styleUrl: './admin-categories-page.component.css',
})
export class AdminCategoriesPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  private readonly dialogs = inject(ActionDialogService);
  private readonly toasts = inject(ToastService);
  /** El campo propio de «Renombrar», declarado en la plantilla para enlazarlo a la señal de esta pantalla. */
  @ViewChild('renameFields', { static: true }) private renameFields!: TemplateRef<ActionDialogBodyContext>;
  readonly maxNameLength = MAX_CATEGORY_NAME_LENGTH;
  readonly categories = signal<AdminCategory[]>([]);
  readonly loading = signal(true);
  /** El error de carga se queda en la pantalla, separado del resultado de cualquier acción. */
  readonly loadError = signal<string | null>(null);
  readonly creating = signal(false);
  /** El error de crear va junto al botón del formulario: crear no es una acción sobre un registro. */
  readonly createError = signal<string | null>(null);
  readonly renameName = signal('');
  readonly renamingCategory = signal<AdminCategory | null>(null);
  /** El nombre nuevo no puede estar vacío ni ser igual al actual. */
  readonly canRename = computed(() => {
    const name = this.renameName().trim();
    return name !== '' && name !== this.renamingCategory()?.name;
  });
  name = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.loadError.set(null);
    this.api
      .categories()
      .pipe(finalize(() => this.loading.set(false)))
      .subscribe({
        next: (items) => this.categories.set(items),
        error: () => this.loadError.set('No fue posible cargar las categorías.'),
      });
  }

  create(): void {
    const name = this.name.trim();
    if (!name || this.creating()) return;

    this.creating.set(true);
    this.createError.set(null);
    this.api
      .createCategory(name)
      .pipe(finalize(() => this.creating.set(false)))
      .subscribe({
        next: (created) => {
          this.name = '';
          this.categories.update((items) => [...items, created].sort(byName));
          this.toasts.success(`Se creó la categoría «${created.name}».`);
        },
        error: (failure: unknown) =>
          this.createError.set(failure instanceof ApiFailure ? failure.message : 'No fue posible crear la categoría.'),
      });
  }

  /** Renombrar: el diálogo trae el campo del nombre y no pide motivo. */
  rename(category: AdminCategory): void {
    this.renamingCategory.set(category);
    this.renameName.set(category.name);
    this.dialogs
      .open({
        title: `Renombrar la categoría «${category.name}»`,
        description: 'Las ofertas que ya la usan mostrarán el nombre nuevo.',
        confirmLabel: 'Renombrar',
        body: this.renameFields,
        canConfirm: this.canRename,
        run: () => this.api.renameCategory(category.id, this.renameName().trim()),
        successMessage: (updated) => `Se renombró la categoría «${updated.name}».`,
        returnFocus: () => this.firstButtonOfRow(category.id),
      })
      .subscribe((updated) => this.replace(updated));
  }

  /** Desactivar no se puede deshacer desde aquí: pide una confirmación sin motivo. */
  deactivate(category: AdminCategory): void {
    this.dialogs
      .open({
        title: `Desactivar la categoría «${category.name}»`,
        description: 'Dejará de estar disponible para nuevas ofertas y no se puede reactivar desde aquí.',
        confirmLabel: 'Desactivar',
        tone: 'danger',
        run: () => this.api.deactivateCategory(category.id),
        successMessage: () => `Se desactivó la categoría «${category.name}».`,
        returnFocus: () => this.firstButtonOfRow(category.id),
      })
      .subscribe((updated) => this.replace(updated));
  }

  setRenameName(value: string): void {
    this.renameName.set(value);
  }

  private replace(updated: AdminCategory): void {
    this.categories.update((items) => items.map((item) => (item.id === updated.id ? updated : item)).sort(byName));
  }

  /** Desactivar quita un botón de la fila: si el que abrió el diálogo ya no existe, el foco va al primero de la fila. */
  private firstButtonOfRow(categoryId: number): HTMLElement | null {
    return document.querySelector<HTMLElement>(`article[data-category-id="${categoryId}"] button`);
  }
}
