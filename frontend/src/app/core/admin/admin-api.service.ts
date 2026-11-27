import { Injectable, inject } from '@angular/core';
import { HttpParams } from '@angular/common/http';
import { ApiHttpService } from '../http/api-http.service';
import { CompanyVerificationResponse, CompanyVerificationStatus } from '../auth/auth-api.service';
import { OfferStatus, OfferType } from '../offers/offers-api.service';
import { OfferModerationAction } from './offer-moderation';
import { ReportCategory, ReportTargetType } from '../moderation/report-labels';

export interface AdminOffer {
  id:number; title:string; authorName:string; categoryName:string; status:OfferStatus; municipality:string;
  type:OfferType; description:string; responsibilities:string; reviewReason:string|null; createdAt:string; updatedAt:string;
  salaryMin:number|null; salaryMax:number|null; address:string|null; contactEmail:string|null;
  /** `true` mientras la oferta está en revisión por reportes; cualquier decisión de moderación lo apaga. */
  reportedForReview:boolean;
}
/** Resumen del objetivo de un reporte: sin teléfono ni datos de quien reportó. `title` y `offerStatus` solo vienen en reportes de ofertas. */
export interface ReportTarget { title:string|null; offerStatus:OfferStatus|null; accountId:number; accountName:string; accountStatus:string; }
export interface AdminReport { id:number; targetType:ReportTargetType; targetId:number; category:ReportCategory; explanation:string|null; status:string; createdAt:string; target:ReportTarget|null; }
/** El contacto de la cuenta de un reporte; abrirlo queda registrado en el historial de moderación. */
export interface ReportContact { accountId:number; accountName:string; phone:string; whatsappUrl:string; }
/** Acción sobre el objetivo que se aplica al resolver: de oferta, `HIDE`, `CLOSE` o `REJECT`; de cuenta, `SUSPEND`. */
export type ReportAction='HIDE'|'CLOSE'|'REJECT'|'SUSPEND';
interface ReportResolutionBody { decision:string; reason:string; action?:ReportAction; suspendedUntil?:string|null; }
/** `warningCount` son las advertencias de la cuenta, contadas por el servidor desde su historial de moderación. */
export interface AdminAccount { id:number; fullName:string; phone:string; phoneVerified:boolean; status:string; roles:string[]; suspendedUntil:string|null; suspensionReason:string|null; warningCount:number; }
/** Una acción registrada en el historial de moderación; `actorId` es texto porque puede ser `SYSTEM`. */
export interface AdminAction { id:number; actorId:string; targetType:string; targetId:number; action:string; reason:string; createdAt:string; }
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
  /** Con `action` actúa también sobre el objetivo en el mismo paso; `suspendedUntil` solo con `SUSPEND` (nulo es permanente). */
  resolveReport(id:number,decision:'RESOLVE'|'DISMISS',reason:string,action?:ReportAction,suspendedUntil?:string|null){
    const body:ReportResolutionBody={decision,reason};
    if(action){body.action=action; if(action==='SUSPEND'){body.suspendedUntil=suspendedUntil??null;}}
    return this.api.patch<AdminReport,ReportResolutionBody>(`/admin/reports/${id}/resolution`,body);
  }
  /** Abre el contacto de la cuenta del reporte; cada llamada queda registrada en el historial de moderación. */
  reportContact(id:number){return this.api.get<ReportContact>(`/admin/reports/${id}/contact`);}
  accounts(){return this.api.getAllPages<AdminAccount>('/admin/accounts');}
  suspendAccount(id:number,reason:string){return this.api.patch<AdminAccount,{suspendedUntil:null;reason:string}>(`/admin/accounts/${id}/suspension`,{suspendedUntil:null,reason});}
  /** Advierte a la cuenta: registra la acción `WARN` y la devuelve; la cuenta no cambia de estado. */
  warnAccount(id:number,reason:string){return this.api.post<AdminAction,{reason:string}>(`/admin/accounts/${id}/warnings`,{reason});}
  restoreAccount(id:number,reason:string){return this.api.patch<AdminAccount,{reason:string}>(`/admin/accounts/${id}/restore`,{reason});}
  pendingCompanyVerifications(){return this.api.getAllPages<CompanyVerificationResponse>('/admin/company-verifications/pending');}
  /** Las verificaciones de un estado (todas las páginas), de la más antigua a la más reciente. */
  companyVerifications(status:CompanyVerificationStatus){return this.api.getAllPages<CompanyVerificationResponse>('/admin/company-verifications',new HttpParams().set('status',status));}
  revokeCompanyVerification(id:number,reason:string){return this.api.patch<CompanyVerificationResponse,{reason:string}>(`/admin/company-verifications/${id}/revocation`,{reason});}
  reviewCompanyVerification(id:number,approved:boolean,reason?:string){
    const body:{approved:boolean;reason?:string}=reason?{approved,reason}:{approved};
    return this.api.patch<CompanyVerificationResponse,{approved:boolean;reason?:string}>(`/admin/company-verifications/${id}`,body);
  }
  categories(){return this.api.getAllPages<AdminCategory>('/admin/categories');}
  createCategory(name:string){return this.api.post<AdminCategory,{name:string}>('/admin/categories',{name});}
  renameCategory(id:number,name:string){return this.api.patch<AdminCategory,{name:string}>(`/admin/categories/${id}`,{name});}
  deactivateCategory(id:number){return this.api.patch<AdminCategory,Record<string,never>>(`/admin/categories/${id}/deactivate`,{});}
}
