import { Injectable, inject, signal } from '@angular/core';
import { CompteursArticles } from '../core/models/models';
import { ArticleService } from '../core/services/article.service';

/**
 * Pastilles du menu d'administration (comme les bulles de WordPress) : nombre de brouillons à finir.
 * L'API le calcule selon le rôle : tous les brouillons pour admin et journaliste (ils relisent),
 * les siens pour un rédacteur (GET /api/articles/admin/compteurs).
 *
 * Le menu charge les compteurs une fois ; les pages qui les rechargent déjà (accueil, liste des
 * articles) appellent `mettreAJour` pour tenir la pastille à jour sans requête de plus.
 */
@Injectable({ providedIn: 'root' })
export class CompteursAdminService {
  private articleService = inject(ArticleService);

  /** null tant que rien n'est chargé (pas de pastille). */
  readonly brouillons = signal<number | null>(null);

  charger(): void {
    this.articleService.compteursAdmin().subscribe({
      next: (compteurs) => this.mettreAJour(compteurs),
      error: () => this.brouillons.set(null)
    });
  }

  mettreAJour(compteurs: CompteursArticles): void {
    this.brouillons.set(compteurs.brouillonsAFinir);
  }
}
