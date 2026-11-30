import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { Article } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { AuthService } from '../../core/services/auth.service';

/** Administration : liste de tous les articles (brouillons compris). */
@Component({
  selector: 'app-admin-articles',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './admin-articles.component.html'
})
export class AdminArticlesComponent implements OnInit {
  private articleService = inject(ArticleService);
  readonly authService = inject(AuthService);

  articles: Article[] = [];
  loading = true;
  erreur = '';
  /** Message laissé par la page d'édition après un enregistrement (history.state). */
  succes: string = history.state?.message ?? '';
  /** Erreur de suppression renvoyée par l'API. */
  erreurAction = '';

  ngOnInit(): void {
    this.chargerArticles();
  }

  chargerArticles(): void {
    this.loading = true;
    this.erreur = '';
    this.articleService.getAllAdmin().subscribe({
      next: (articles) => {
        this.articles = articles;
        this.loading = false;
      },
      error: (err) => {
        // Sans ce message, une erreur s'affichait comme "Aucun article pour le moment"
        this.erreur = err.error?.message ?? 'Impossible de charger les articles.';
        this.loading = false;
      }
    });
  }

  /** Mêmes règles que l'API : seuls admin et journaliste suppriment. */
  peutSupprimer(): boolean {
    return this.authService.hasAnyRole(['admin', 'journaliste']);
  }

  /** Mêmes règles que l'API : admin et journaliste modifient tout, un rédacteur seulement ses articles. */
  peutModifier(article: Article): boolean {
    return this.peutSupprimer() || article.auteurId === this.authService.currentUser()?.id;
  }

  supprimerArticle(article: Article): void {
    if (!confirm(`Supprimer l'article "${article.titre}" ?`)) {
      return;
    }
    this.erreurAction = '';
    this.succes = '';
    this.articleService.delete(article.id).subscribe({
      next: () => {
        this.succes = `Article « ${article.titre} » supprimé.`;
        this.chargerArticles();
      },
      error: (err) => (this.erreurAction = err.error?.message ?? 'La suppression a échoué.')
    });
  }
}
