/** Metadatos de una página; el backend pagina toda colección con este cuerpo exacto. */
export interface PageInfo {
  readonly size: number;
  readonly number: number;
  readonly totalElements: number;
  readonly totalPages: number;
}

/** Una página de una colección: el `data` de cualquier listado de la API. */
export interface Page<T> {
  readonly content: T[];
  readonly page: PageInfo;
}
