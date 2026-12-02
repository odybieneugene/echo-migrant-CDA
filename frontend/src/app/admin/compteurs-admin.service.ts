import { Injectable, inject, signal } from '@angular/core';
import { Article } from '../core/models/models';
import { ArticleService } from '../core/services/article.service';
import { AuthService } from '../core/services/auth.service';

/**
 * Pastilles du menu d'administration (comme les bulles de WordPress) : nombre de brouillons à finir.
 * Admin et journaliste voient tous les brouillons (ils relisent), un rédacteur seulement les siens.
 *
 * Pas de requête à chaque page : le menu charge les articles une fois, puis les pages qui rechargent
 * déjà la liste (accueil, liste des articles) appellent `depuis(articles)` pour tenir la pastille à jour.
 */
@Injectable({ providedIn: 'root' })
export class CompteursAdminService {
  private articleService = inject(ArticleService);
  private authService = inject(AuthService);

  /** null tant que rien n'est chargé (pas de pastille). */
  readonly brouillons = signal<number | null>(null);

  charger(): void {
    this.articleService.getAllAdmin().subscribe({
      next: (articles) => this.depuis(articles),
      error: () => this.brouillons.set(null)
    });
  }

  depuis(articles: Article[]): void {
    const toutLeMonde = this.authService.hasAnyRole(['admin', 'journaliste']);
    const moi = this.authService.currentUser()?.id;
    this.brouillons.set(articles.filter((a) =>
      (a.statut?.nom ?? 'brouillon') === 'brouillon' && (toutLeMonde || a.auteurId === moi)).length);
  }
}
