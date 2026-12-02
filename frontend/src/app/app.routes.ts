import { Routes } from '@angular/router';
import { HomeComponent } from './pages/home/home.component';
import { ActualitesComponent } from './pages/actualites/actualites.component';
import { ArticleDetailComponent } from './pages/article-detail/article-detail.component';
import { LoginComponent } from './pages/login/login.component';
import { roleGuard } from './core/guards/role.guard';
import { authGuard } from './core/guards/auth.guard';

export const routes: Routes = [
  { path: '', component: HomeComponent },
  { path: 'actualites', component: ActualitesComponent },
  { path: 'actualites/:id', component: ArticleDetailComponent },
  { path: 'login', component: LoginComponent },
  // Administration façon WordPress (admin/admin.routes.ts), chargée seulement à l'ouverture de /dashboard.
  {
    path: 'dashboard',
    canActivate: [roleGuard],
    loadChildren: () => import('./admin/admin.routes').then((m) => m.ADMIN_ROUTES)
  },
  {
    path: 'mon-compte',
    canActivate: [authGuard],
    loadComponent: () => import('./pages/mon-compte/mon-compte.component').then((m) => m.MonCompteComponent)
  },
  { path: '**', redirectTo: '' }
];
