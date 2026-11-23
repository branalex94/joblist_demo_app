import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { Page } from '../models/page.model';

export type OfferType = 'JOB' | 'SERVICE';
export type OfferStatus = 'PENDING_REVIEW' | 'ACTIVE' | 'INACTIVE' | 'REJECTED' | 'WITHDRAWN' | 'HIDDEN' | 'CLOSED';

export interface OfferCategory { id: number; name: string; }
export interface OfferRequest {
  type: OfferType; categoryId: number; title: string; description: string; responsibilities: string;
  municipality: string; salaryMin: number | null; salaryMax: number | null; address: string | null;
  contactEmail: string | null;
}
export interface PublicOffer {
  id: number; authorId: number; authorName: string; categoryId: number; categoryName: string; type: OfferType;
  title: string; description: string; responsibilities: string; municipality: string;
  salaryMin: number | null; salaryMax: number | null; contactEmail: string | null; createdAt: string;
}
/** El contacto del autor de una oferta de servicio, solo para cuentas verificadas. */
export interface OfferContact { phone: string; whatsappUrl: string; }
export interface OwnOffer extends PublicOffer {
  authorPhone: string; address: string | null; status: OfferStatus;
  reviewReason: string | null; updatedAt: string;
}

@Injectable({ providedIn: 'root' })
export class OffersApiService {
  private readonly api = inject(ApiHttpService);

  categories() { return this.api.getAllPages<OfferCategory>('/categories'); }
  search(filters: { q?: string; categoryId?: number; type?: OfferType; municipality?: string; page?: number; size?: number }) {
    let params = new HttpParams().set('page', filters.page ?? 0).set('size', filters.size ?? 12);
    if (filters.q?.trim()) params = params.set('q', filters.q.trim());
    if (filters.categoryId) params = params.set('categoryId', filters.categoryId);
    if (filters.type) params = params.set('type', filters.type);
    if (filters.municipality?.trim()) params = params.set('municipality', filters.municipality.trim());
    return this.api.get<Page<PublicOffer>>('/offers', params);
  }
  get(id: number) { return this.api.get<PublicOffer>(`/offers/${id}`); }
  contact(id: number) { return this.api.get<OfferContact>(`/offers/${id}/contact`); }
  mine() { return this.api.getAllPages<OwnOffer>('/offers/mine'); }
  /** Las `size` ofertas propias más recientes, con el total; para el dashboard, sin recorrer todas las páginas. */
  mineRecent(size: number) {
    return this.api.get<Page<OwnOffer>>('/offers/mine', new HttpParams().set('page', 0).set('size', size));
  }
  create(request: OfferRequest) { return this.api.post<OwnOffer, OfferRequest>('/offers', request); }
  update(id: number, request: OfferRequest) { return this.api.patch<OwnOffer, OfferRequest>(`/offers/${id}`, request); }
  /** Cierra una oferta activa propia; el servidor cierra también sus postulaciones abiertas. */
  close(id: number) { return this.api.post<OwnOffer, Record<string, never>>(`/offers/${id}/close`, {}); }
}
