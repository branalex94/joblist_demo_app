import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { apiOk, apiPage } from '../../../../core/http/api-envelope.testing';
import { AdminCategory } from '../../../../core/admin/admin-api.service';
import { AdminCategoriesPageComponent } from './admin-categories-page.component';

const category = (id: number, name: string, active = true): AdminCategory => ({ id, name, active });

describe('AdminCategoriesPageComponent', () => {
  let controller: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AdminCategoriesPageComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    controller = TestBed.inject(HttpTestingController);
  });

  afterEach(() => controller.verify());

  function load() {
    const fixture = TestBed.createComponent(AdminCategoriesPageComponent);
    fixture.detectChanges();
    controller.expectOne((r) => r.url === 'http://localhost:8080/api/admin/categories')
      .flush(apiPage([category(1, 'Comercio'), category(2, 'Servicios')]));
    return fixture.componentInstance;
  }

  it('adds the created category to the list keeping the alphabetical order', () => {
    const page = load();

    page.name = 'Construcción';
    page.create();
    const request = controller.expectOne('http://localhost:8080/api/admin/categories');
    expect(request.request.method).toBe('POST');
    request.flush(apiOk(category(3, 'Construcción')), { status: 201, statusText: 'Created' });

    expect(page.categories().map((item) => item.name)).toEqual(['Comercio', 'Construcción', 'Servicios']);
    expect(page.name).toBe('');
  });

  it('replaces the category with the one returned by deactivate', () => {
    const page = load();

    page.deactivate(category(2, 'Servicios'));
    controller.expectOne('http://localhost:8080/api/admin/categories/2/deactivate')
      .flush(apiOk(category(2, 'Servicios', false)));

    expect(page.categories().find((item) => item.id === 2)?.active).toBeFalse();
    expect(page.categories().length).toBe(2);
  });
});
