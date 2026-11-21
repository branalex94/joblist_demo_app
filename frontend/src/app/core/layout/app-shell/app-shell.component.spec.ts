import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { Component } from '@angular/core';
import { SessionService } from '../../auth/session.service';
import { AppShellComponent } from './app-shell.component';

@Component({ standalone: true, template: '<main>Contenido hijo</main>' })
class ChildComponent {}

describe('AppShellComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([{ path: '', component: AppShellComponent, children: [{ path: 'child', component: ChildComponent }] }]),
        provideHttpClient(), provideHttpClientTesting(),
        { provide: SessionService, useValue: { isAuthenticated: signal(null) } },
      ],
    });
  });

  it('renders one header above the content of the child route', async () => {
    const harness = await RouterTestingHarness.create();
    await harness.navigateByUrl('/child');
    const element = harness.routeNativeElement as HTMLElement;

    expect(element.querySelectorAll('header').length).toBe(1);
    expect(element.querySelector('main')?.textContent).toContain('Contenido hijo');
    expect(element.querySelector('header')!.compareDocumentPosition(element.querySelector('main')!))
      .toBe(Node.DOCUMENT_POSITION_FOLLOWING);
  });
});
