import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { Article, Commentaire } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { CommentaireService } from '../../core/services/commentaire.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';
import { correspond, pluriel } from '../outils';

/**
 * Commentaires (admin), sur le modèle de WordPress : auteur avec avatar, commentaire, article concerné,
 * date ; recherche (?q=), suppression d'un commentaire ou de plusieurs à la fois.
 */
@Component({
  selector: 'app-admin-commentaires',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, AvatarComponent],
  templateUrl: './admin-commentaires.component.html',
  styleUrl: './admin-commentaires.component.scss'
})
export class AdminCommentairesComponent implements OnInit {
  private commentaireService = inject(CommentaireService);
  private articleService = inject(ArticleService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  commentaires: Commentaire[] = [];
  /** Titre de chaque article, par identifiant (les commentaires ne portent que l'identifiant). */
  private titres = new Map<number, string>();
  loading = true;
  erreur = '';
  succes = '';
  erreurAction = '';

  recherche = '';
  saisieRecherche = '';
  selection = new Set<number>();
  enCours = false;

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.recherche = params.get('q') ?? '';
      this.saisieRecherche = this.recherche;
      this.selection.clear();
    });
    this.charger();
  }

  charger(): void {
    this.loading = true;
    forkJoin({
      commentaires: this.commentaireService.getAll(),
      articles: this.articleService.getAllAdmin().pipe(catchError(() => of([] as Article[])))
    }).subscribe({
      next: ({ commentaires, articles }) => {
        this.commentaires = commentaires;
        this.titres = new Map(articles.map((a) => [a.id, a.titre]));
        this.loading = false;
      },
      error: (err) => {
        this.erreur = err.error?.message ?? 'Impossible de charger les commentaires.';
        this.loading = false;
      }
    });
  }

  titreArticle(id: number): string {
    return this.titres.get(id) ?? `Article n° ${id}`;
  }

  prenom(nomComplet: string): string {
    return nomComplet.split(' ')[0];
  }

  nom(nomComplet: string): string {
    return nomComplet.split(' ').slice(1).join(' ');
  }

  get filtres(): Commentaire[] {
    return this.commentaires.filter((c) =>
      !this.recherche || correspond(this.recherche, c.contenu, c.utilisateurNomComplet, this.titreArticle(c.articleId)));
  }

  rechercher(): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { q: this.saisieRecherche.trim() || null } });
  }

  get toutSelectionne(): boolean {
    return this.filtres.length > 0 && this.filtres.every((c) => this.selection.has(c.id));
  }

  basculerTout(coche: boolean): void {
    for (const commentaire of this.filtres) {
      if (coche) {
        this.selection.add(commentaire.id);
      } else {
        this.selection.delete(commentaire.id);
      }
    }
  }

  basculer(commentaire: Commentaire, coche: boolean): void {
    if (coche) {
      this.selection.add(commentaire.id);
    } else {
      this.selection.delete(commentaire.id);
    }
  }

  supprimerSelection(): void {
    const choisis = this.commentaires.filter((c) => this.selection.has(c.id));
    if (choisis.length > 0 && confirm(`Supprimer définitivement ${pluriel(choisis.length, 'commentaire')} ?`)) {
      this.supprimer(choisis);
    }
  }

  supprimerUn(commentaire: Commentaire): void {
    if (confirm(`Supprimer le commentaire de ${commentaire.utilisateurNomComplet} ?`)) {
      this.supprimer([commentaire]);
    }
  }

  private supprimer(choisis: Commentaire[]): void {
    this.enCours = true;
    this.succes = '';
    this.erreurAction = '';
    const requetes: Observable<number | null>[] = choisis.map((c) =>
      this.commentaireService.delete(c.id).pipe(map(() => c.id), catchError(() => of(null))));
    forkJoin(requetes).subscribe((resultats) => {
      const supprimes = new Set(resultats.filter((id): id is number => id !== null));
      this.commentaires = this.commentaires.filter((c) => !supprimes.has(c.id));
      supprimes.forEach((id) => this.selection.delete(id));
      if (supprimes.size > 0) {
        this.succes = `${pluriel(supprimes.size, 'commentaire')} ${supprimes.size > 1 ? 'supprimés' : 'supprimé'}.`;
      }
      if (supprimes.size < choisis.length) {
        this.erreurAction = `${pluriel(choisis.length - supprimes.size, 'commentaire')} n'${choisis.length - supprimes.size > 1 ? 'ont' : 'a'} pas pu être supprimé${choisis.length - supprimes.size > 1 ? 's' : ''}.`;
      }
      this.enCours = false;
    });
  }
}
