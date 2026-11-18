import { Injectable, inject } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { EMPTY, Observable, expand, map, reduce } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Page } from '../models/page.model';
import { ApiResponse } from './api-response.model';

/** Tamaño máximo de página del backend: el helper `getAllPages` lo usa para recorrer una colección completa. */
const MAX_PAGE_SIZE = 100;
/** Tope de páginas que recorre `getAllPages`, para no encadenar peticiones sin fin ante una colección enorme. */
const MAX_PAGES = 50;

/**
 * Único punto de lectura de las respuestas exitosas: toda respuesta llega envuelta en `ApiResponse<T>` y los
 * servicios reciben solo `data`. Los errores los normaliza `apiErrorInterceptor`.
 */
@Injectable({ providedIn: 'root' })
export class ApiHttpService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = environment.apiUrl.replace(/\/$/, '');

  get<T>(path: string, params?: HttpParams): Observable<T> {
    return this.http.get<ApiResponse<T>>(this.url(path), { params }).pipe(map(unwrap));
  }

  post<TResponse, TBody>(path: string, body: TBody): Observable<TResponse> {
    return this.http.post<ApiResponse<TResponse>>(this.url(path), body).pipe(map(unwrap));
  }

  put<TResponse, TBody>(path: string, body: TBody): Observable<TResponse> {
    return this.http.put<ApiResponse<TResponse>>(this.url(path), body).pipe(map(unwrap));
  }

  patch<TResponse, TBody>(path: string, body: TBody): Observable<TResponse> {
    return this.http.patch<ApiResponse<TResponse>>(this.url(path), body).pipe(map(unwrap));
  }

  delete<TResponse>(path: string): Observable<TResponse> {
    return this.http.delete<ApiResponse<TResponse>>(this.url(path)).pipe(map(unwrap));
  }

  /**
   * Recorre todas las páginas de una colección (de a 100) y entrega los elementos juntos. Es un puente para las
   * pantallas que aún muestran la lista completa: no trunca en silencio, y se detiene en el tope de páginas.
   */
  getAllPages<T>(path: string, params: HttpParams = new HttpParams(), maxPages: number = MAX_PAGES): Observable<T[]> {
    const fetchPage = (page: number): Observable<Page<T>> =>
      this.get<Page<T>>(path, params.set('page', page).set('size', MAX_PAGE_SIZE));

    return fetchPage(0).pipe(
      expand((current) => {
        const next = current.page.number + 1;
        return next < current.page.totalPages && next < maxPages ? fetchPage(next) : EMPTY;
      }),
      reduce((all, current) => all.concat(current.content), [] as T[]),
    );
  }

  private url(path: string): string {
    return `${this.baseUrl}/${path.replace(/^\//, '')}`;
  }
}

function unwrap<T>(response: ApiResponse<T>): T {
  return response.data;
}
