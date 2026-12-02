import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { Commentaire } from '../../core/models/models';
import { CommentaireService } from '../../core/services/commentaire.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';
import { pluriel } from '../outils';

export const COMMENTAIRES_PAR_PAGE = 20;

/**
 * Commentaires (admin), sur le modèle de WordPress : auteur avec avatar, commentaire, article concerné,
 * date ; recherche (?q=) et pagination (?page= à partir de 1) faites par l'API ;
 * suppression d'un commentaire ou de plusieurs à la fois.
 */
@Component({
    selector: 'app-admin-commentaires',
    imports: [CommonModule, FormsModule, RouterLink, AvatarComponent],
    templateUrl: './admin-commentaires.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    styleUrl: './admin-commentaires.component.scss'
})
export class AdminCommentairesComponent implements OnInit {
  private commentaireService = inject(CommentaireService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);

  /** Commentaires de la page affichée. */
  commentaires: Commentaire[] = [];
  total = 0;
  nbPages = 1;
  loading = true;
  erreur = '';
  succes = '';
  erreurAction = '';

  recherche = '';
  saisieRecherche = '';
  page = 1;
  selection = new Set<number>();
  enCours = false;

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      this.recherche = params.get('q') ?? '';
      this.saisieRecherche = this.recherche;
      const page = Number(params.get('page'));
      this.page = Number.isInteger(page) && page > 0 ? page : 1;
      this.selection.clear();
      this.charger();
    });
  }

  charger(): void {
    this.loading = true;
    this.commentaireService.pageAdmin({ q: this.recherche || null, page: this.page - 1, taille: COMMENTAIRES_PAR_PAGE })
      .subscribe({
        next: (page) => {
          this.commentaires = page.contenu;
          this.total = page.totalElements;
          this.nbPages = Math.max(1, page.totalPages);
          this.loading = false;
          if (this.page > this.nbPages) {
            this.allerPage(this.nbPages);
          }
        },
        error: (err) => {
          this.erreur = err.error?.message ?? 'Impossible de charger les commentaires.';
          this.loading = false;
        }
      });
  }

  titreArticle(commentaire: Commentaire): string {
    return commentaire.articleTitre ?? `Article n° ${commentaire.articleId}`;
  }

  prenom(nomComplet: string): string {
    return nomComplet.split(' ')[0];
  }

  nom(nomComplet: string): string {
    return nomComplet.split(' ').slice(1).join(' ');
  }

  rechercher(): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: { q: this.saisieRecherche.trim() || null, page: null } });
  }

  allerPage(page: number): void {
    this.router.navigate([], {
      relativeTo: this.route, queryParams: { page: page > 1 ? String(page) : null }, queryParamsHandling: 'merge'
    });
  }

  get toutSelectionne(): boolean {
    return this.commentaires.length > 0 && this.commentaires.every((c) => this.selection.has(c.id));
  }

  basculerTout(coche: boolean): void {
    for (const commentaire of this.commentaires) {
      this.basculer(commentaire, coche);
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
      const supprimes = resultats.filter((id): id is number => id !== null).length;
      const rates = choisis.length - supprimes;
      if (supprimes > 0) {
        this.succes = `${pluriel(supprimes, 'commentaire')} ${supprimes > 1 ? 'supprimés' : 'supprimé'}.`;
      }
      if (rates > 0) {
        this.erreurAction = `${pluriel(rates, 'commentaire')} n'${rates > 1 ? 'ont' : 'a'} pas pu être supprimé${rates > 1 ? 's' : ''}.`;
      }
      this.enCours = false;
      this.selection.clear();
      this.charger();
    });
  }
}
