import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminAccount } from '../../../../core/admin/admin-api.service';
@Component({selector:'app-admin-users-page',standalone:true,imports:[RouterLink],templateUrl:'./admin-users-page.component.html',styleUrl:'./admin-users-page.component.css'})
export class AdminUsersPageComponent implements OnInit {
  private readonly api=inject(AdminApiService);readonly accounts=signal<AdminAccount[]>([]);readonly message=signal('');readonly reason=signal('');
  ngOnInit(){this.load();}load(){this.api.accounts().subscribe({next:items=>this.accounts.set(items),error:()=>this.message.set('No fue posible cargar las cuentas.')});}
  action(account:AdminAccount,suspend:boolean){const reason=this.reason().trim();if(!reason){this.message.set('Escribe un motivo para la acción.');return;}const request=suspend?this.api.suspendAccount(account.id,reason):this.api.restoreAccount(account.id,reason);request.subscribe({next:()=>{this.message.set('Cuenta actualizada.');this.reason.set('');this.load();},error:()=>this.message.set('No fue posible actualizar la cuenta.')});}
}
