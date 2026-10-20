import { Component, OnInit, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminReport } from '../../../../core/admin/admin-api.service';
@Component({selector:'app-admin-reports-page',standalone:true,imports:[RouterLink,DatePipe],templateUrl:'./admin-reports-page.component.html',styleUrl:'./admin-reports-page.component.css'})
export class AdminReportsPageComponent implements OnInit {
  private readonly api=inject(AdminApiService);readonly reports=signal<AdminReport[]>([]);readonly message=signal('');readonly reason=signal('');
  ngOnInit(){this.load();}load(){this.api.reports().subscribe({next:items=>this.reports.set(items),error:()=>this.message.set('No fue posible cargar los reportes.')});}
  resolve(report:AdminReport,decision:'RESOLVE'|'DISMISS'){const reason=this.reason().trim();if(!reason){this.message.set('Escribe el motivo de resolución.');return;}this.api.resolveReport(report.id,decision,reason).subscribe({next:()=>{this.message.set('Reporte actualizado.');this.reason.set('');this.load();},error:()=>this.message.set('No fue posible actualizar el reporte.')});}
}
