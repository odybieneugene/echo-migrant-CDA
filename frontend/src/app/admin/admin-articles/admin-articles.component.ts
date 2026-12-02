import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Observable, catchError, forkJoin, map, of } from 'rxjs';
import { Article } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { AuthService } from '../../core/services/auth.service';
import { correspond, pluriel } from '../outils';
import { CompteursAdminService } from '../compteurs-admin.service';

export type FiltreStatut = 'tous' | 'publie' | 'brouillon' | 'archive';
export type ActionGroupee = '' | 'publie' | 'brouillon' | 'archive' | 'supprimer';

const LIBELLES_STATUTS: Record<string, string> = { publie: 'Publié', brouillon: 'Brouillon', archive: 'Archivé' };
const ARTICLES_PAR_PAGE = 20;

/** Statut d'un article ; sans statut = brouillon (règle de l'API). */
export function statutDe(article: Article): string {
  return article.statut?.nom ?? 'brouillon';
}

/**
 * Liste des articles, sur le modèle de WordPress : vues par statut avec leur nombre, « Mes articles »,
 * recherche, actions sous le titre au survol, actions groupées et pagination.
 * Les filtres sont dans l'adresse (?statut=, ?auteur=moi, ?q=, ?page=) : un lien ou « Précédent » les conserve.
 * Les droits sont ceux de l'API : un rédacteur ne modifie que ses articles, seuls admin et journaliste suppriment.
 */
@Component({
  selector: 'app-admin-articles',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  templateUrl: './admin-articles.component.html',
  styleUrl: './admin-articles.component.scss'
})
export class AdminArticlesComponent implements OnInit {
  private articleService = inject(ArticleService);
  private route = inject(ActivatedRoute);
  private router = inject(Router);
  readonly authService = inject(AuthService);
  private compteurs = inject(CompteursAdminService);

  readonly libellesStatuts = LIBELLES_STATUTS;
  readonly vues: { valeur: FiltreStatut; libelle: string }[] = [
    { valeur: 'tous', libelle: 'Tous' },
    { valeur: 'publie', libelle: 'Publiés' },
    { valeur: 'brouillon', libelle: 'Brouillons' },
    { valeur: 'archive', libelle: 'Archivés' }
  ];

  articles: Article[] = [];
  loading = true;
  erreur = '';
  /** Message laissé par la page d'édition après un enregistrement (history.state), ou résultat d'une action. */
  succes: string = history.state?.message ?? '';
  erreurAction = '';

  // Filtres (lus dans l'adresse)
  statut: FiltreStatut = 'tous';
  mesArticles = false;
  recherche = '';
  page = 1;
  /** Saisie en cours dans le champ de recherche (appliquée au clic sur « Rechercher »). */
  saisieRecherche = '';

  selection = new Set<number>();
  actionGroupee: ActionGroupee = '';
  enCours = false;

  ngOnInit(): void {
    this.route.queryParamMap.subscribe((params) => {
      const statut = params.get('statut');
      this.statut = statut === 'publie' || statut === 'brouillon' || statut === 'archive' ? statut : 'tous';
      this.mesArticles = params.get('auteur') === 'moi';
      this.recherche = params.get('q') ?? '';
      this.saisieRecherche = this.recherche;
      const page = Number(params.get('page'));
      this.page = Number.isInteger(page) && page > 0 ? page : 1;
      this.selection.clear();
    });
    this.chargerArticles();
  }

  chargerArticles(): void {
    this.loading = true;
    this.erreur = '';
    this.articleService.getAllAdmin().subscribe({
      next: (articles) => {
        this.articles = articles;
        this.compteurs.depuis(articles);
        this.loading = false;
        this.retirerSelectionDisparue();
      },
      error: (err) => {
        // Sans ce message, une erreur s'affichait comme "Aucun article pour le moment"
        this.erreur = err.error?.message ?? 'Impossible de charger les articles.';
        this.loading = false;
      }
    });
  }

  // ---- Vues et filtres ----

  get idMoi(): number | undefined {
    return this.authService.currentUser()?.id;
  }

  /** Nombre d'articles de chaque vue (« Tous (12) | Publiés (10) | ... »), avant la recherche. */
  compter(vue: FiltreStatut | 'moi'): number {
    if (vue === 'moi') {
      return this.articles.filter((a) => a.auteurId === this.idMoi).length;
    }
    return vue === 'tous' ? this.articles.length : this.articles.filter((a) => statutDe(a) === vue).length;
  }

  /** Articles de la vue choisie, après la recherche (titre, résumé, auteur, catégorie). */
  get filtres(): Article[] {
    return this.articles
      .filter((a) => this.statut === 'tous' || statutDe(a) === this.statut)
      .filter((a) => !this.mesArticles || a.auteurId === this.idMoi)
      .filter((a) => !this.recherche || correspond(this.recherche, a.titre, a.resume, a.auteurNomComplet, a.categorie?.nom));
  }

  get nbPages(): number {
    return Math.max(1, Math.ceil(this.filtres.length / ARTICLES_PAR_PAGE));
  }

  /** Articles de la page courante. */
  get visibles(): Article[] {
    const page = Math.min(this.page, this.nbPages);
    return this.filtres.slice((page - 1) * ARTICLES_PAR_PAGE, page * ARTICLES_PAR_PAGE);
  }

  /** Paramètres d'adresse d'une vue (on repart de la page 1, la recherche est conservée). */
  parametresVue(vue: FiltreStatut | 'moi'): Record<string, string | null> {
    return {
      statut: vue === 'tous' || vue === 'moi' ? null : vue,
      auteur: vue === 'moi' ? 'moi' : null,
      q: this.recherche || null,
      page: null
    };
  }

  vueActive(vue: FiltreStatut | 'moi'): boolean {
    return vue === 'moi' ? this.mesArticles : !this.mesArticles && this.statut === vue;
  }

  rechercher(): void {
    this.naviguer({ q: this.saisieRecherche.trim() || null, page: null });
  }

  allerPage(page: number): void {
    this.naviguer({ page: page > 1 ? String(page) : null });
  }

  private naviguer(params: Record<string, string | null>): void {
    this.router.navigate([], { relativeTo: this.route, queryParams: params, queryParamsHandling: 'merge' });
  }

  // ---- Droits (mêmes règles que l'API) ----

  /** Seuls admin et journaliste suppriment. */
  peutSupprimer(): boolean {
    return this.authService.hasAnyRole(['admin', 'journaliste']);
  }

  /** Admin et journaliste modifient tout, un rédacteur seulement ses articles. */
  peutModifier(article: Article): boolean {
    return this.peutSupprimer() || article.auteurId === this.idMoi;
  }

  // ---- Sélection et actions groupées ----

  get selectionnables(): Article[] {
    return this.visibles.filter((a) => this.peutModifier(a));
  }

  get toutSelectionne(): boolean {
    const possibles = this.selectionnables;
    return possibles.length > 0 && possibles.every((a) => this.selection.has(a.id));
  }

  basculerTout(coche: boolean): void {
    for (const article of this.selectionnables) {
      if (coche) {
        this.selection.add(article.id);
      } else {
        this.selection.delete(article.id);
      }
    }
  }

  basculer(article: Article, coche: boolean): void {
    if (coche) {
      this.selection.add(article.id);
    } else {
      this.selection.delete(article.id);
    }
  }

  appliquerActionGroupee(): void {
    const action = this.actionGroupee;
    const choisis = this.articles.filter((a) => this.selection.has(a.id));
    if (!action || choisis.length === 0) {
      return;
    }
    if (action === 'supprimer') {
      if (!this.peutSupprimer() || !confirm(`Supprimer définitivement ${pluriel(choisis.length, 'article')} ?`)) {
        return;
      }
    }
    this.executer(action, choisis);
  }

  /** Action sous le titre d'un article (un seul article). */
  agirSur(article: Article, action: Exclude<ActionGroupee, ''>): void {
    if (action === 'supprimer' && !confirm(`Supprimer l'article "${article.titre}" ?`)) {
      return;
    }
    this.executer(action, [article]);
  }

  private executer(action: Exclude<ActionGroupee, ''>, choisis: Article[]): void {
    this.enCours = true;
    this.succes = '';
    this.erreurAction = '';
    // Chaque article est traité à part : un refus (ex. 403) n'empêche pas les autres
    const requetes: Observable<string | null>[] = choisis.map((article) => {
      const requete: Observable<unknown> = action === 'supprimer'
        ? this.articleService.delete(article.id)
        : this.articleService.changerStatut(article.id, action);
      return requete.pipe(
        map(() => null),
        catchError((err) => of(`« ${article.titre} » : ${err.error?.message ?? 'échec'}`))
      );
    });
    forkJoin(requetes).subscribe((resultats) => {
      const echecs = resultats.filter((r): r is string => r !== null);
      const reussis = choisis.length - echecs.length;
      if (reussis > 0) {
        this.succes = this.messageReussite(action, reussis);
      }
      if (echecs.length > 0) {
        this.erreurAction = echecs.join(' ; ');
      }
      this.enCours = false;
      this.actionGroupee = '';
      this.selection.clear();
      this.chargerArticles();
    });
  }

  private messageReussite(action: Exclude<ActionGroupee, ''>, n: number): string {
    const article = pluriel(n, 'article');
    switch (action) {
      case 'supprimer': return `${article} ${n > 1 ? 'supprimés' : 'supprimé'}.`;
      case 'publie': return `${article} ${n > 1 ? 'publiés' : 'publié'}.`;
      case 'archive': return `${article} ${n > 1 ? 'archivés' : 'archivé'}.`;
      default: return `${article} ${n > 1 ? 'passés' : 'passé'} en brouillon.`;
    }
  }

  private retirerSelectionDisparue(): void {
    const ids = new Set(this.articles.map((a) => a.id));
    for (const id of [...this.selection]) {
      if (!ids.has(id)) {
        this.selection.delete(id);
      }
    }
  }

  statutDe = statutDe;
}
