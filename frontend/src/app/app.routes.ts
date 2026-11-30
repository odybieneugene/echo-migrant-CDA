import { Routes } from '@angular/router';
import { HomeComponent } from './pages/home/home.component';
import { ActualitesComponent } from './pages/actualites/actualites.component';
import { ArticleDetailComponent } from './pages/article-detail/article-detail.component';
import { LoginComponent } from './pages/login/login.component';
import { MonCompteComponent } from './pages/mon-compte/mon-compte.component';
import { roleGuard } from './core/guards/role.guard';
import { authGuard } from './core/guards/auth.guard';
import { adminGuard } from './core/guards/admin.guard';
import { AdminLayoutComponent } from './admin/admin-layout/admin-layout.component';
import { AdminAccueilComponent } from './admin/admin-accueil/admin-accueil.component';
import { AdminArticlesComponent } from './admin/admin-articles/admin-articles.component';
import { AdminArticleEditionComponent } from './admin/admin-article-edition/admin-article-edition.component';
import { AdminCommentairesComponent } from './admin/admin-commentaires/admin-commentaires.component';
import { DashboardUtilisateursComponent } from './components/dashboard-utilisateurs/dashboard-utilisateurs.component';
import { DashboardNewsletterComponent } from './components/dashboard-newsletter/dashboard-newsletter.component';

export const routes: Routes = [
  { path: '', component: HomeComponent },
  { path: 'actualites', component: ActualitesComponent },
  { path: 'actualites/:id', component: ArticleDetailComponent },
  { path: 'login', component: LoginComponent },
  // Administration façon WordPress : menu à gauche, une adresse par page (voir admin/admin-layout)
  {
    path: 'dashboard',
    component: AdminLayoutComponent,
    canActivate: [roleGuard],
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
  },
  { path: 'mon-compte', component: MonCompteComponent, canActivate: [authGuard] },
  { path: '**', redirectTo: '' }
];
