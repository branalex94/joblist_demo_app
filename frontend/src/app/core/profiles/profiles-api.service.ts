import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { Page } from '../models/page.model';

/** Perfil que ve quien busca trabajadores: el nombre llega recortado y no hay ningún dato de contacto. */
export interface PublicProfile {
  fullName: string; skills: string; experience: string; bio: string; updatedAt: string;
}
export type ProfileSort = 'updatedAt,desc' | 'updatedAt,asc';

@Injectable({ providedIn: 'root' })
export class ProfilesApiService {
  private readonly api = inject(ApiHttpService);

  search(filters: { q?: string; page?: number; size?: number; sort?: ProfileSort }) {
    let params = new HttpParams().set('page', filters.page ?? 0).set('size', filters.size ?? 12);
    if (filters.q?.trim()) params = params.set('q', filters.q.trim());
    if (filters.sort) params = params.set('sort', filters.sort);
    return this.api.get<Page<PublicProfile>>('/profiles', params);
  }
}
