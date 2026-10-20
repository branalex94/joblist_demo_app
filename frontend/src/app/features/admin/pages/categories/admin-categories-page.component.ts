import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AdminApiService, AdminCategory } from '../../../../core/admin/admin-api.service';
@Component({selector:'app-admin-categories-page',standalone:true,imports:[FormsModule,RouterLink],templateUrl:'./admin-categories-page.component.html',styleUrl:'./admin-categories-page.component.css'})
export class AdminCategoriesPageComponent implements OnInit {
  private readonly api=inject(AdminApiService);readonly categories=signal<AdminCategory[]>([]);readonly message=signal('');name='';
  ngOnInit(){this.load();}load(){this.api.categories().subscribe({next:items=>this.categories.set(items),error:()=>this.message.set('No fue posible cargar las categorías.')});}
  create(){const name=this.name.trim();if(!name)return;this.api.createCategory(name).subscribe({next:()=>{this.name='';this.load();},error:()=>this.message.set('No fue posible crear la categoría.')});}
  rename(category:AdminCategory){const name=window.prompt('Nuevo nombre de categoría',category.name)?.trim();if(!name)return;this.api.renameCategory(category.id,name).subscribe({next:()=>this.load(),error:()=>this.message.set('No fue posible renombrar la categoría.')});}
  deactivate(category:AdminCategory){this.api.deactivateCategory(category.id).subscribe({next:()=>this.load(),error:()=>this.message.set('No fue posible desactivar la categoría.')});}
}
