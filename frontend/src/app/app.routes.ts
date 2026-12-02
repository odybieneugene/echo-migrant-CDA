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
  // Pages rarement ouvertes : chargées à la demande, hors du paquet initial
  {
    path: 'mot-de-passe-oublie',
    loadComponent: () => import('./pages/compte/mot-de-passe-oublie.component').then((m) => m.MotDePasseOublieComponent)
  },
  {
    path: 'reinitialiser-mot-de-passe',
    loadComponent: () => import('./pages/compte/reinitialiser-mot-de-passe.component').then((m) => m.ReinitialiserMotDePasseComponent)
  },
  // Liens reçus par email (même page, action choisie par data.action)
  {
    path: 'verifier-email',
    data: { action: 'verifier-email' },
    loadComponent: () => import('./pages/compte/lien-email.component').then((m) => m.LienEmailComponent)
  },
  {
    path: 'newsletter/desinscription',
    data: { action: 'desinscription-newsletter' },
    loadComponent: () => import('./pages/compte/lien-email.component').then((m) => m.LienEmailComponent)
  },
  {
    path: 'mentions-legales',
    loadComponent: () => import('./pages/legal/mentions-legales.component').then((m) => m.MentionsLegalesComponent)
  },
  {
    path: 'confidentialite',
    loadComponent: () => import('./pages/legal/confidentialite.component').then((m) => m.ConfidentialiteComponent)
  },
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
