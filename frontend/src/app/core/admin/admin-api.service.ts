import { Injectable, inject } from '@angular/core';
import { ApiHttpService } from '../http/api-http.service';

export interface AdminOffer { id:number; title:string; authorName:string; categoryName:string; status:string; municipality:string; }
export interface AdminReport { id:number; targetType:'OFFER'|'USER'; targetId:number; category:string; explanation:string|null; status:string; createdAt:string; }
export interface AdminAccount { id:number; fullName:string; phone:string; phoneVerified:boolean; status:string; roles:string[]; suspendedUntil:string|null; suspensionReason:string|null; }
export interface AdminCategory { id:number; name:string; active:boolean; }

/** Las acciones de estado devuelven el recurso ya actualizado; las pantallas lo usan en lugar de recargar la lista. */
@Injectable({providedIn:'root'})
export class AdminApiService {
  private readonly api=inject(ApiHttpService);
  pendingOffers(){return this.api.getAllPages<AdminOffer>('/admin/offers/pending');}
  reviewOffer(id:number,approved:boolean,reason:string){return this.api.patch<AdminOffer,{approved:boolean;reason:string}>(`/admin/offers/${id}/review`,{approved,reason});}
  reports(){return this.api.getAllPages<AdminReport>('/admin/reports');}
  resolveReport(id:number,decision:'RESOLVE'|'DISMISS',reason:string){return this.api.patch<AdminReport,{decision:string;reason:string}>(`/admin/reports/${id}/resolution`,{decision,reason});}
  accounts(){return this.api.getAllPages<AdminAccount>('/admin/accounts');}
  suspendAccount(id:number,reason:string){return this.api.patch<AdminAccount,{suspendedUntil:null;reason:string}>(`/admin/accounts/${id}/suspension`,{suspendedUntil:null,reason});}
  restoreAccount(id:number,reason:string){return this.api.patch<AdminAccount,{reason:string}>(`/admin/accounts/${id}/restore`,{reason});}
  categories(){return this.api.getAllPages<AdminCategory>('/admin/categories');}
  createCategory(name:string){return this.api.post<AdminCategory,{name:string}>('/admin/categories',{name});}
  renameCategory(id:number,name:string){return this.api.patch<AdminCategory,{name:string}>(`/admin/categories/${id}`,{name});}
  deactivateCategory(id:number){return this.api.patch<AdminCategory,Record<string,never>>(`/admin/categories/${id}/deactivate`,{});}
}
