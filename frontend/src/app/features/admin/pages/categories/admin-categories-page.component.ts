import { LogoutButtonComponent } from '../../../../shared/ui/logout-button/logout-button.component';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AdminApiService, AdminCategory } from '../../../../core/admin/admin-api.service';
import { LoadingStateComponent } from '../../../../shared/ui/request-state/loading-state.component';

@Component({
  selector: 'app-admin-categories-page',
  standalone: true,
  imports: [LogoutButtonComponent, FormsModule, RouterLink, LoadingStateComponent],
  templateUrl: './admin-categories-page.component.html',
  styleUrl: './admin-categories-page.component.css',
})
export class AdminCategoriesPageComponent implements OnInit {
  private readonly api = inject(AdminApiService);
  readonly categories = signal<AdminCategory[]>([]);
  readonly message = signal('');
  readonly loading = signal(true);
  readonly creating = signal(false);
  readonly updatingCategoryId = signal<number | null>(null);
  name = '';

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading.set(true);
    this.api.categories().subscribe({
      next: (items) => this.categories.set(items),
      error: () => {
        this.message.set('No fue posible cargar las categorías.');
        this.loading.set(false);
      },
      complete: () => this.loading.set(false),
    });
  }

  create(): void {
    const name = this.name.trim();
    if (!name || this.creating()) return;

    this.creating.set(true);
    this.message.set('');
    this.api.createCategory(name).subscribe({
      next: (created) => {
        this.name = '';
        this.categories.update((items) => [...items, created].sort((a, b) => a.name.localeCompare(b.name)));
      },
      error: () => {
        this.message.set('No fue posible crear la categoría.');
        this.creating.set(false);
      },
      complete: () => this.creating.set(false),
    });
  }

  rename(category: AdminCategory): void {
    if (this.updatingCategoryId() !== null) return;
    const name = window.prompt('Nuevo nombre de categoría', category.name)?.trim();
    if (!name) return;

    this.updateCategory(category.id, this.api.renameCategory(category.id, name),
      'No fue posible renombrar la categoría.');
  }

  deactivate(category: AdminCategory): void {
    if (this.updatingCategoryId() !== null) return;
    this.updateCategory(category.id, this.api.deactivateCategory(category.id),
      'No fue posible desactivar la categoría.');
  }

  private updateCategory(categoryId: number, request: Observable<AdminCategory>, error: string): void {
    this.updatingCategoryId.set(categoryId);
    this.message.set('');
    request.subscribe({
      next: (updated) => this.categories.update((items) =>
        items.map((item) => item.id === updated.id ? updated : item).sort((a, b) => a.name.localeCompare(b.name))),
      error: () => {
        this.message.set(error);
        this.updatingCategoryId.set(null);
      },
      complete: () => this.updatingCategoryId.set(null),
    });
  }
}
