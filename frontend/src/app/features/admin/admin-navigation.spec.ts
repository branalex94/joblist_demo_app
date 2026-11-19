import { Type } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { AdminCategoriesPageComponent } from './pages/categories/admin-categories-page.component';
import { AdminCompanyVerificationsPageComponent } from './pages/company-verifications/admin-company-verifications-page.component';
import { AdminOffersPageComponent } from './pages/offers/admin-offers-page.component';
import { AdminReportsPageComponent } from './pages/reports/admin-reports-page.component';
import { AdminUsersPageComponent } from './pages/users/admin-users-page.component';

describe('Admin navigation', () => {
  const pages: [string, Type<unknown>][] = [
    ['offers', AdminOffersPageComponent],
    ['reports', AdminReportsPageComponent],
    ['users', AdminUsersPageComponent],
    ['categories', AdminCategoriesPageComponent],
    ['company-verifications', AdminCompanyVerificationsPageComponent],
  ];

  for (const [name, component] of pages) {
    it(`links to the company verification page from the ${name} page`, () => {
      TestBed.configureTestingModule({
        imports: [component],
        providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
      });
      const fixture = TestBed.createComponent(component);
      fixture.detectChanges();

      const link = (fixture.nativeElement as HTMLElement)
        .querySelector<HTMLAnchorElement>('nav a[href="/admin/company-verifications"]');
      expect(link?.textContent?.trim()).toBe('Verificación de empresas');
    });
  }
});
