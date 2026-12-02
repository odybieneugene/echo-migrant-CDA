import { Routes } from '@angular/router';
import { adminGuard } from '../core/guards/admin.guard';
import { AdminLayoutComponent } from './admin-layout/admin-layout.component';
import { AdminAccueilComponent } from './admin-accueil/admin-accueil.component';
import { AdminArticlesComponent } from './admin-articles/admin-articles.component';
import { AdminArticleEditionComponent } from './admin-article-edition/admin-article-edition.component';
import { AdminCommentairesComponent } from './admin-commentaires/admin-commentaires.component';
import { DashboardUtilisateursComponent } from '../components/dashboard-utilisateurs/dashboard-utilisateurs.component';
import { DashboardNewsletterComponent } from '../components/dashboard-newsletter/dashboard-newsletter.component';
import { MonCompteComponent } from '../pages/mon-compte/mon-compte.component';

/**
 * Pages de l'administration (/dashboard), chargées à la demande depuis app.routes.ts :
 * les visiteurs du site public ne téléchargent pas ce code.
 * Ne pas importer ces composants ailleurs que dans ce fichier, sinon ils retournent dans le paquet initial.
 */
export const ADMIN_ROUTES: Routes = [
  {
    path: '',
    component: AdminLayoutComponent,
    children: [
      { path: '', component: AdminAccueilComponent, title: 'Tableau de bord · Echo Migrant' },
      { path: 'articles', component: AdminArticlesComponent, title: 'Articles · Echo Migrant' },
      { path: 'articles/nouveau', component: AdminArticleEditionComponent, title: 'Ajouter un article · Echo Migrant' },
      { path: 'articles/:id', component: AdminArticleEditionComponent, title: "Modifier l'article · Echo Migrant" },
      { path: 'commentaires', component: AdminCommentairesComponent, canActivate: [adminGuard], title: 'Commentaires · Echo Migrant' },
      { path: 'utilisateurs', component: DashboardUtilisateursComponent, canActivate: [adminGuard], title: 'Utilisateurs · Echo Migrant' },
      { path: 'newsletter', component: DashboardNewsletterComponent, canActivate: [adminGuard], title: 'Newsletter · Echo Migrant' },
      { path: 'profil', component: MonCompteComponent, title: 'Profil · Echo Migrant' },
      { path: '**', redirectTo: '' }
    ]
  }
];
