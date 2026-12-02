import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { CompteursAdminService } from '../compteurs-admin.service';
import { forkJoin, of, catchError, Observable } from 'rxjs';
import { Article, Commentaire } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { AuthService } from '../../core/services/auth.service';
import { CommentaireService } from '../../core/services/commentaire.service';
import { UtilisateurService } from '../../core/services/utilisateur.service';
import { NewsletterService } from '../../core/services/newsletter.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';

/** Nombre d'articles par statut ; un article sans statut compte comme brouillon (règle de l'API). */
export function compterParStatut(articles: Article[]): { publie: number; brouillon: number; archive: number } {
  const total = { publie: 0, brouillon: 0, archive: 0 };
  for (const article of articles) {
    const statut = article.statut?.nom ?? 'brouillon';
    if (statut === 'publie' || statut === 'archive') {
      total[statut]++;
    } else {
      total.brouillon++;
    }
  }
  return total;
}

/** Du plus récent au plus ancien (dernière modification). */
function parDateDecroissante(a: Article, b: Article): number {
  return (b.updatedAt ?? b.createdAt).localeCompare(a.updatedAt ?? a.createdAt);
}

/**
 * Tableau de bord, sur le modèle de WordPress : « D'un coup d'œil » (chiffres clés),
 * « Activité » (publications et commentaires récents), « Brouillon rapide ».
 * Les chiffres réservés à l'admin (commentaires, comptes, newsletter) ne sont demandés qu'à l'admin.
 */
@Component({
  selector: 'app-admin-accueil',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, AvatarComponent],
  templateUrl: './admin-accueil.component.html',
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

  articles: Article[] = [];
  compteurs = { publie: 0, brouillon: 0, archive: 0 };
  publiesRecents: Article[] = [];
  mesBrouillons: Article[] = [];
  /** null = chiffre non disponible (pas admin, ou erreur de chargement). */
  commentaires: Commentaire[] | null = null;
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
      articles: this.articleService.getAllAdmin(),
      commentaires: reserveAdmin(() => this.commentaireService.getAll()),
      utilisateurs: reserveAdmin(() => this.utilisateurService.getAll()),
      abonnes: reserveAdmin(() => this.newsletterService.getAll())
    }).subscribe({
      next: (donnees) => {
        this.majArticles(donnees.articles);
        this.commentaires = donnees.commentaires;
        this.nbUtilisateurs = donnees.utilisateurs?.length ?? null;
        this.nbAbonnes = donnees.abonnes?.length ?? null;
        this.chargement = false;
      },
      error: (err) => {
        this.erreur = err.error?.message ?? 'Impossible de charger le tableau de bord.';
        this.chargement = false;
      }
    });
  }

  /** Titre de l'article commenté (les commentaires ne portent que son identifiant). */
  titreArticle(id: number): string {
    return this.articles.find((a) => a.id === id)?.titre ?? `Article n° ${id}`;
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
        this.majArticles([article, ...this.articles]);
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

  private majArticles(articles: Article[]): void {
    this.pastilles.depuis(articles);
    this.articles = articles;
    this.compteurs = compterParStatut(articles);
    const moi = this.authService.currentUser()?.id;
    this.publiesRecents = articles.filter((a) => a.statut?.nom === 'publie').sort(parDateDecroissante).slice(0, 5);
    this.mesBrouillons = articles
      .filter((a) => (a.statut?.nom ?? 'brouillon') === 'brouillon' && a.auteurId === moi)
      .sort(parDateDecroissante)
      .slice(0, 3);
  }
}
