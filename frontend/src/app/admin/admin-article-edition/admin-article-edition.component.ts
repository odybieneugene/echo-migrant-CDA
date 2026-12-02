import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Article, ArticleRequest } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { DashboardArticleFormComponent } from '../../components/dashboard-article-form/dashboard-article-form.component';

/** Administration : écrire un article (/dashboard/articles/nouveau) ou le modifier (/dashboard/articles/:id). */
@Component({
    selector: 'app-admin-article-edition',
    imports: [RouterLink, DashboardArticleFormComponent],
    changeDetection: ChangeDetectionStrategy.Eager,
    template: `
    <div class="d-flex flex-wrap align-items-center gap-2 mb-3">
      <h1 class="h2 mb-0">{{ id ? "Modifier l'article" : 'Ajouter un article' }}</h1>
      <a class="btn btn-sm btn-outline-secondary" routerLink="/dashboard/articles">Retour aux articles</a>
    </div>

    @if (erreur) {
      <div class="alert alert-danger alert-dismissible" role="alert">
        {{ erreur }}
        <button type="button" class="btn-close" aria-label="Fermer" (click)="erreur = ''"></button>
      </div>
    }

    @if (chargement) {
      <div class="text-center py-5"><div class="spinner-border" role="status"></div></div>
    } @else if (!id || article) {
      <div class="bg-white border p-3 p-md-4">
        <app-dashboard-article-form [article]="article" (save)="enregistrer($event)" (cancel)="retour()">
        </app-dashboard-article-form>
      </div>
    }
  `
})
export class AdminArticleEditionComponent implements OnInit {
  private articleService = inject(ArticleService);
  private router = inject(Router);
  private route = inject(ActivatedRoute);

  id: number | null = null;
  article: Article | null = null;
  chargement = false;
  erreur = '';

  ngOnInit(): void {
    const id = Number(this.route.snapshot.paramMap.get('id'));
    if (!Number.isInteger(id) || id <= 0) {
      return; // nouvel article
    }
    this.id = id;
    this.chargement = true;
    this.articleService.getById(id).subscribe({
      next: (article) => {
        this.article = article;
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = err.error?.message ?? 'Article introuvable.';
        this.chargement = false;
      }
    });
  }

  enregistrer(event: { data: ArticleRequest; image: File | null }): void {
    const requete$ = this.id
      ? this.articleService.update(this.id, event.data, event.image)
      : this.articleService.create(event.data, event.image);
    this.erreur = '';
    requete$.subscribe({
      next: (article) => this.router.navigate(['/dashboard/articles'], {
        state: { message: `Article « ${article.titre} » ${this.id ? 'mis à jour' : 'créé'}.` }
      }),
      // Le formulaire reste affiché : la saisie n'est pas perdue
      error: (err) => {
        const champs = err.error?.fieldErrors as Record<string, string> | undefined;
        this.erreur = champs ? Object.values(champs).join(' ') : (err.error?.message ?? "L'enregistrement a échoué.");
        window.scrollTo({ top: 0 });
      }
    });
  }

  retour(): void {
    this.router.navigate(['/dashboard/articles']);
  }
}
