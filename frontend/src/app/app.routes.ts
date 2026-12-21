import { Routes } from '@angular/router';

export const routes: Routes = [
  { path: '', pathMatch: 'full', redirectTo: 'cases' },
  { path: 'cases', loadComponent: () => import('./cases/case-list/case-list').then(m => m.CaseList) },
  { path: 'cases/new', loadComponent: () => import('./cases/case-intake/case-intake').then(m => m.CaseIntake) },
  { path: 'cases/:id', loadComponent: () => import('./cases/case-analysis/case-analysis').then(m => m.CaseAnalysis) },
  { path: 'cases/:id/review', loadComponent: () => import('./cases/case-review/case-review').then(m => m.CaseReview) },
  { path: '**', redirectTo: 'cases' }
];
