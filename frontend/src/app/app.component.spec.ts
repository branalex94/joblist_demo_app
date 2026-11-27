import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { ToastService } from './core/feedback/toast.service';
import { AppComponent } from './app.component';

@Component({ standalone: true, template: '<main>Primera pantalla</main>' })
class FirstScreenComponent {}

@Component({ standalone: true, template: '<main>Segunda pantalla</main>' })
class SecondScreenComponent {}

describe('AppComponent', () => {
  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [AppComponent],
      providers: [
        provideRouter([
          { path: 'primera', component: FirstScreenComponent },
          { path: 'segunda', component: SecondScreenComponent },
        ]),
      ],
    });
  });

  it('mounts the toast container next to the router outlet and not inside any screen', async () => {
    const fixture = TestBed.createComponent(AppComponent);
    await TestBed.inject(Router).navigateByUrl('/primera');
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    const host = root.querySelector('app-toast-host');
    expect(host).not.toBeNull();
    expect(host!.parentElement).toBe(root);
    expect(root.querySelector('main')!.contains(host)).toBeFalse();
    expect(root.querySelector('main')!.textContent).toContain('Primera pantalla');
  });

  it('keeps a toast that was launched before a navigation visible on the next screen', async () => {
    const fixture = TestBed.createComponent(AppComponent);
    const router = TestBed.inject(Router);
    await router.navigateByUrl('/primera');
    fixture.detectChanges();
    const toasts = TestBed.inject(ToastService);

    const id = toasts.success('Teléfono verificado. Ya puedes iniciar sesión.');
    await router.navigateByUrl('/segunda');
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('main')!.textContent).toContain('Segunda pantalla');
    expect(root.querySelector('[role="status"]')!.textContent).toContain('Teléfono verificado. Ya puedes iniciar sesión.');
    toasts.dismiss(id);
  });

  it('has the live regions in the page before any toast exists', () => {
    const fixture = TestBed.createComponent(AppComponent);
    fixture.detectChanges();
    const root = fixture.nativeElement as HTMLElement;

    expect(root.querySelector('[role="status"]')).not.toBeNull();
    expect(root.querySelector('[role="alert"]')).not.toBeNull();
  });
});
