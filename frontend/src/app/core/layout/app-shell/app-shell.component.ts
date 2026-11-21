import { Component } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AppHeaderComponent } from '../app-header/app-header.component';

/** Layout de las pantallas de la persona usuaria: la cabecera común y, debajo, la pantalla de la ruta hija. */
@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [AppHeaderComponent, RouterOutlet],
  templateUrl: './app-shell.component.html',
  styleUrl: './app-shell.component.css',
})
export class AppShellComponent {}
