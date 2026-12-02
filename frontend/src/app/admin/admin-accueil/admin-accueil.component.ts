import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CompteursAdminService } from '../compteurs-admin.service';
import { forkJoin, of, catchError, Observable } from 'rxjs';
import { Article, Commentaire, CompteursArticles } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { AuthService } from '../../core/services/auth.service';
import { CommentaireService } from '../../core/services/commentaire.service';
import { UtilisateurService } from '../../core/services/utilisateur.service';
import { NewsletterService } from '../../core/services/newsletter.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';

/**
 * Tableau de bord, sur le modèle de WordPress : « D'un coup d'œil » (chiffres clés),
 * « Activité » (publications et commentaires récents), « Brouillon rapide ».
 * Les chiffres réservés à l'admin (commentaires, comptes, newsletter) ne sont demandés qu'à l'admin.
 * Rien n'est chargé en entier : compteurs calculés par l'API et petites pages (5 publiés, 3 brouillons, 5 commentaires).
 */
@Component({
    selector: 'app-admin-accueil',
    imports: [CommonModule, ReactiveFormsModule, RouterLink, AvatarComponent],
    templateUrl: './admin-accueil.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    styleUrl: './admin-accueil.component.scss'
})
export class AdminAccueilComponent implements OnInit {
  readonly authService = inject(AuthService);
  private articleService = inject(ArticleService);
  private pastilles = inject(CompteursAdminService);
  private commentaireService = inject(CommentaireService);
  private utilisateurService = inject(UtilisateurService);
  private newsletterService = inject(NewsletterService);
  private fb = inject(FormBuilder);

  chargement = true;
  erreur = '';

  compteurs: CompteursArticles = { tous: 0, moi: 0, publie: 0, brouillon: 0, archive: 0, brouillonsAFinir: 0 };
  publiesRecents: Article[] = [];
  mesBrouillons: Article[] = [];
  /** null = chiffre non disponible (pas admin, ou erreur de chargement). */
  commentaires: Commentaire[] | null = null;
  nbCommentaires: number | null = null;
  nbUtilisateurs: number | null = null;
  nbAbonnes: number | null = null;

  readonly brouillonRapide = this.fb.nonNullable.group({
    titre: ['', [Validators.required, Validators.maxLength(255)]],
    contenu: ['']
  });
  enregistrement = false;
  messageBrouillon: { type: 'success' | 'danger'; texte: string } | null = null;

  get estAdmin(): boolean {
    return this.authService.hasRole('admin');
  }

  ngOnInit(): void {
    const reserveAdmin = <T>(requete: () => Observable<T>): Observable<T | null> =>
      this.estAdmin ? requete().pipe(catchError(() => of(null))) : of(null);

    forkJoin({
      compteurs: this.articleService.compteursAdmin(),
      publies: this.articleService.rechercherAdmin({ statut: 'publie', page: 0, taille: 5 }),
      brouillons: this.articleService.rechercherAdmin({ statut: 'brouillon', mesArticles: true, page: 0, taille: 3 }),
      commentaires: reserveAdmin(() => this.commentaireService.pageAdmin({ page: 0, taille: 5 })),
      utilisateurs: reserveAdmin(() => this.utilisateurService.rechercher({ page: 0, taille: 1 })),
      abonnes: reserveAdmin(() => this.newsletterService.rechercher({ page: 0, taille: 1 }))
    }).subscribe({
      next: (donnees) => {
        this.majCompteurs(donnees.compteurs);
        this.publiesRecents = donnees.publies.contenu;
        this.mesBrouillons = donnees.brouillons.contenu;
        this.commentaires = donnees.commentaires?.contenu ?? null;
        this.nbCommentaires = donnees.commentaires?.totalElements ?? null;
        this.nbUtilisateurs = donnees.utilisateurs?.totalElements ?? null;
        this.nbAbonnes = donnees.abonnes?.totalElements ?? null;
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = err.error?.message ?? 'Impossible de charger le tableau de bord.';
        this.chargement = false;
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

  /** « Brouillon rapide » : un titre (et un texte) suffisent ; l'API enregistre l'article en brouillon. */
  enregistrerBrouillon(): void {
    if (this.brouillonRapide.invalid) {
      this.brouillonRapide.markAllAsTouched();
      return;
    }
    const { titre, contenu } = this.brouillonRapide.getRawValue();
    this.enregistrement = true;
    this.messageBrouillon = null;
    this.articleService.create({ titre: titre.trim(), contenu: contenu.trim() || undefined }).subscribe({
      next: (article) => {
        this.enregistrement = false;
        this.brouillonRapide.reset();
        this.mesBrouillons = [article, ...this.mesBrouillons].slice(0, 3);
        this.majCompteurs({
          ...this.compteurs,
          tous: this.compteurs.tous + 1,
          moi: this.compteurs.moi + 1,
          brouillon: this.compteurs.brouillon + 1,
          brouillonsAFinir: this.compteurs.brouillonsAFinir + 1
        });
        this.messageBrouillon = { type: 'success', texte: `Brouillon « ${article.titre} » enregistré.` };
      },
      error: (err) => {
        this.enregistrement = false;
        const champs = err.error?.fieldErrors as Record<string, string> | undefined;
        this.messageBrouillon = {
          type: 'danger',
          texte: champs ? Object.values(champs).join(' ') : (err.error?.message ?? "L'enregistrement a échoué.")
        };
      }
    });
  }

  private majCompteurs(compteurs: CompteursArticles): void {
    this.compteurs = compteurs;
    this.pastilles.mettreAJour(compteurs);
  }
}
