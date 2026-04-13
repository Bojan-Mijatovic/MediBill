import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'tariffario' },
  {
    path: 'tariffario',
    loadComponent: () => import('./features/tariffs/tariffs.component').then((m) => m.TariffsComponent),
  },
];
