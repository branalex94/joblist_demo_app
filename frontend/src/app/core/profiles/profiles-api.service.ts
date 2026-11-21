import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { Page } from '../models/page.model';
import { ExperienceRange, SkillType } from './profile-labels';

/** Perfil que ve quien busca trabajadores: el nombre llega recortado y no hay ningún dato de contacto. */
export interface PublicProfile {
  fullName: string; skills: string; experience: string; bio: string;
  experienceRange: ExperienceRange | null; skillTypes: SkillType[]; updatedAt: string;
}
/** El perfil laboral propio; `GET /profiles/me` devuelve `data` nulo si la persona aún no lo creó. */
export interface OwnProfile extends PublicProfile { available: boolean; publiclyVisible: boolean; }
export type ProfileSort = 'updatedAt,desc' | 'updatedAt,asc';

@Injectable({ providedIn: 'root' })
export class ProfilesApiService {
  private readonly api = inject(ApiHttpService);

  own() { return this.api.get<OwnProfile | null>('/profiles/me'); }

  search(filters: {
    q?: string; experienceRanges?: readonly ExperienceRange[]; skillTypes?: readonly SkillType[];
    page?: number; size?: number; sort?: ProfileSort;
  }) {
    let params = new HttpParams().set('page', filters.page ?? 0).set('size', filters.size ?? 12);
    if (filters.q?.trim()) params = params.set('q', filters.q.trim());
    if (filters.sort) params = params.set('sort', filters.sort);
    // Un solo parámetro con los valores separados por coma; solo si hay alguno.
    if (filters.experienceRanges?.length) params = params.set('experienceRanges', filters.experienceRanges.join(','));
    if (filters.skillTypes?.length) params = params.set('skillTypes', filters.skillTypes.join(','));
    return this.api.get<Page<PublicProfile>>('/profiles', params);
  }
}
