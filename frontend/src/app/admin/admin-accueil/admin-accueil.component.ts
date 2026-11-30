import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

/** Tableau de bord : page d'accueil de l'administration (blocs détaillés à venir). */
@Component({
  selector: 'app-admin-accueil',
  standalone: true,
  imports: [RouterLink],
  template: `
    <h1 class="h2 mb-3">Tableau de bord</h1>
    <div class="bg-white border p-3">
      <p class="mb-2">Bienvenue, {{ authService.currentUser()?.prenom }}.</p>
      <a class="btn btn-sm btn-primary" routerLink="/dashboard/articles/nouveau">Écrire un article</a>
    </div>
  `
})
export class AdminAccueilComponent {
  readonly authService = inject(AuthService);
}
