import { APP_INITIALIZER, ApplicationConfig } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideRouter } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { apiErrorInterceptor } from './core/http/api-error.interceptor';
import { authInterceptor } from './core/auth/auth.interceptor';
import { SessionService } from './core/auth/session.service';
import { routes } from './app.routes';

function restoreSession(session: SessionService): () => Promise<void> {
  return () => firstValueFrom(session.restore());
}

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes),
    provideHttpClient(withInterceptors([apiErrorInterceptor, authInterceptor])),
    { provide: APP_INITIALIZER, multi: true, deps: [SessionService], useFactory: restoreSession },
  ],
};
