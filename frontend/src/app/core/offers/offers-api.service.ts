import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';

export type OfferType = 'JOB' | 'SERVICE';
export type OfferStatus = 'PENDING_REVIEW' | 'ACTIVE' | 'INACTIVE' | 'REJECTED' | 'WITHDRAWN' | 'CLOSED';

export interface OfferCategory { id: number; name: string; }
export interface OfferRequest {
  type: OfferType; categoryId: number; title: string; description: string; responsibilities: string;
  municipality: string; salaryMin: number | null; salaryMax: number | null; address: string | null;
}
export interface PublicOffer {
  id: number; authorName: string; categoryId: number; categoryName: string; type: OfferType;
  title: string; description: string; responsibilities: string; municipality: string;
  salaryMin: number | null; salaryMax: number | null; createdAt: string;
}
export interface OwnOffer extends PublicOffer {
  authorId: number; authorPhone: string; address: string | null; status: OfferStatus;
  reviewReason: string | null; updatedAt: string;
}
export interface PagedResult<T> { content: T[]; totalElements: number; totalPages: number; number: number; size: number; }

@Injectable({ providedIn: 'root' })
export class OffersApiService {
  private readonly api = inject(ApiHttpService);

  categories() { return this.api.get<OfferCategory[]>('/categories'); }
  search(filters: { q?: string; categoryId?: number; type?: OfferType; municipality?: string; page?: number }) {
    let params = new HttpParams().set('page', filters.page ?? 0).set('size', 12);
    if (filters.q?.trim()) params = params.set('q', filters.q.trim());
    if (filters.categoryId) params = params.set('categoryId', filters.categoryId);
    if (filters.type) params = params.set('type', filters.type);
    if (filters.municipality?.trim()) params = params.set('municipality', filters.municipality.trim());
    return this.api.get<PagedResult<PublicOffer>>('/offers', params);
  }
  get(id: number) { return this.api.get<PublicOffer>(`/offers/${id}`); }
  mine() { return this.api.get<OwnOffer[]>('/offers/mine'); }
  create(request: OfferRequest) { return this.api.post<OwnOffer, OfferRequest>('/offers', request); }
  update(id: number, request: OfferRequest) { return this.api.patch<OwnOffer, OfferRequest>(`/offers/${id}`, request); }
}
