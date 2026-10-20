import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminOffer } from '../../../../core/admin/admin-api.service';
@Component({selector:'app-admin-offers-page',standalone:true,imports:[RouterLink],templateUrl:'./admin-offers-page.component.html',styleUrl:'./admin-offers-page.component.css'})
export class AdminOffersPageComponent implements OnInit {
  private readonly api=inject(AdminApiService); readonly offers=signal<AdminOffer[]>([]); readonly message=signal(''); readonly reason=signal('');
  ngOnInit(){this.load();} load(){this.api.pendingOffers().subscribe({next:items=>this.offers.set(items),error:()=>this.message.set('No fue posible cargar las ofertas pendientes.')});}
  review(offer:AdminOffer,approved:boolean){const reason=this.reason().trim();if(!reason){this.message.set('Escribe el motivo de la decisión.');return;}this.api.reviewOffer(offer.id,approved,reason).subscribe({next:()=>{this.message.set('Decisión registrada.');this.reason.set('');this.load();},error:()=>this.message.set('No fue posible guardar la decisión.')});}
}
