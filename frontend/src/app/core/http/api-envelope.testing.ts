import { ApiResponse, ApiResponseDetail } from './api-response.model';

/** Cuerpo de éxito del backend para las pruebas: el sobre con `code` `OK`. */
export function apiOk<T>(data: T, path = '/api/test'): ApiResponse<T> {
  return { data, code: 'OK', msg: 'Operación exitosa.', details: [], timestamp: '2026-11-18T15:00:00.000Z', path };
}

/** Cuerpo de error del backend para las pruebas: el sobre con `data` nulo y un `code` del catálogo. */
export function apiError(
  code: string,
  msg: string,
  details: ApiResponseDetail[] = [],
  path = '/api/test',
): ApiResponse<null> {
  return { data: null, code, msg, details, timestamp: '2026-11-18T15:00:00.000Z', path };
}

/** Cuerpo de éxito de una colección para las pruebas: una sola página con todos los elementos. */
export function apiPage<T>(content: T[], path = '/api/test'): ApiResponse<{
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}> {
  return apiOk({
    content,
    page: { size: 100, number: 0, totalElements: content.length, totalPages: content.length === 0 ? 0 : 1 },
  }, path);
}
