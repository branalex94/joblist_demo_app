import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { CompanyVerificationResponse } from '../auth/auth-api.service';
import { OfferStatus, OfferType } from '../offers/offers-api.service';
import { OfferModerationAction } from './offer-moderation';
import { ReportCategory, ReportTargetType } from '../moderation/report-labels';

export interface AdminOffer {
  id:number; title:string; authorName:string; categoryName:string; status:OfferStatus; municipality:string;
  type:OfferType; description:string; responsibilities:string; reviewReason:string|null; createdAt:string; updatedAt:string;
}
export interface AdminReport { id:number; targetType:ReportTargetType; targetId:number; category:ReportCategory; explanation:string|null; status:string; createdAt:string; }
export interface AdminAccount { id:number; fullName:string; phone:string; phoneVerified:boolean; status:string; roles:string[]; suspendedUntil:string|null; suspensionReason:string|null; }
export interface AdminCategory { id:number; name:string; active:boolean; }

/** Las acciones de estado devuelven el recurso ya actualizado; las pantallas lo usan en lugar de recargar la lista. */
@Injectable({providedIn:'root'})
export class AdminApiService {
  private readonly api=inject(ApiHttpService);
  /** Las ofertas de un estado; la cola de pendientes va de la más antigua a la más reciente y el resto, al revés. */
  offers(status:OfferStatus){
    let params=new HttpParams().set('status',status);
    if(status!=='PENDING_REVIEW'){params=params.set('sort','createdAt,desc');}
    return this.api.getAllPages<AdminOffer>('/admin/offers',params);
  }
  moderateOffer(id:number,action:OfferModerationAction,reason:string){return this.api.patch<AdminOffer,{reason:string}>(`/admin/offers/${id}/moderation?action=${action}`,{reason});}
  reports(){return this.api.getAllPages<AdminReport>('/admin/reports');}
  resolveReport(id:number,decision:'RESOLVE'|'DISMISS',reason:string){return this.api.patch<AdminReport,{decision:string;reason:string}>(`/admin/reports/${id}/resolution`,{decision,reason});}
  accounts(){return this.api.getAllPages<AdminAccount>('/admin/accounts');}
  suspendAccount(id:number,reason:string){return this.api.patch<AdminAccount,{suspendedUntil:null;reason:string}>(`/admin/accounts/${id}/suspension`,{suspendedUntil:null,reason});}
  restoreAccount(id:number,reason:string){return this.api.patch<AdminAccount,{reason:string}>(`/admin/accounts/${id}/restore`,{reason});}
  pendingCompanyVerifications(){return this.api.getAllPages<CompanyVerificationResponse>('/admin/company-verifications/pending');}
  reviewCompanyVerification(id:number,approved:boolean,reason?:string){
    const body:{approved:boolean;reason?:string}=reason?{approved,reason}:{approved};
    return this.api.patch<CompanyVerificationResponse,{approved:boolean;reason?:string}>(`/admin/company-verifications/${id}`,body);
  }
  categories(){return this.api.getAllPages<AdminCategory>('/admin/categories');}
  createCategory(name:string){return this.api.post<AdminCategory,{name:string}>('/admin/categories',{name});}
  renameCategory(id:number,name:string){return this.api.patch<AdminCategory,{name:string}>(`/admin/categories/${id}`,{name});}
  deactivateCategory(id:number){return this.api.patch<AdminCategory,Record<string,never>>(`/admin/categories/${id}/deactivate`,{});}
}
