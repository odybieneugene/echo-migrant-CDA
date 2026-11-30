export interface Utilisateur {
  id: number;
  nom: string;
  prenom: string;
  email: string;
  roles: string[];
  /** URL de la photo de profil ; absente ou null -> avatar avec les initiales. */
  photoUrl?: string | null;
}

/** Réponse de connexion : les jetons n'y figurent pas, ils sont dans des cookies HttpOnly illisibles par JavaScript. */
export interface AuthResponse {
  user: Utilisateur;
  /** Fin de la session (au-delà, il faut se reconnecter), en millisecondes depuis 1970 */
  expiration: number;
  /** Fin du jeton d'accès de 15 minutes : le front rafraîchit la session juste avant */
  expirationAcces: number;
}

export interface NomDescription {
  id: number;
  nom: string;
  description?: string;
}

export interface TagSeo {
  id: number;
  motCle: string;
}

export interface Article {
  id: number;
  titre: string;
  resume?: string;
  contenu?: string;
  imageCouverture?: string;
  metaTitre?: string;
  metaDescription?: string;
  metaKeywords?: string;
  estEnVedette: boolean;
  categorie?: NomDescription;
  typeArticle?: NomDescription;
  format?: NomDescription;
  statut?: NomDescription;
  auteurId?: number;
  auteurNomComplet?: string;
  tagsSeo: TagSeo[];
  createdAt: string;
  updatedAt: string;
}

/** Une page de résultats de l'API (`PageResponse` côté backend). `page` commence à 0. */
export interface PageResponse<T> {
  contenu: T[];
  page: number;
  taille: number;
  totalElements: number;
  totalPages: number;
}

/** Critères de GET /api/articles/recherche. */
export interface CriteresRecherche {
  categorie?: number | null;
  q?: string | null;
  page: number;
  taille: number;
}

export interface ArticleRequest {
  titre: string;
  resume?: string;
  contenu?: string;
  categorieId?: number;
  typeArticleId?: number;
  formatId?: number;
  statutId?: number;
  metaTitre?: string;
  metaDescription?: string;
  metaKeywords?: string;
  estEnVedette?: boolean;
  tagSeoIds?: number[];
}

export interface Commentaire {
  id: number;
  contenu: string;
  articleId: number;
  utilisateurId: number;
  utilisateurNomComplet: string;
  utilisateurPhotoUrl?: string | null;
  createdAt: string;
}

export interface InscriptionNewsletter {
  id: number;
  email: string;
  createdAt: string;
}

/** Visuel des articles sans image de couverture (fichier local dans public/img). */
export const IMAGE_ARTICLE_PAR_DEFAUT = '/img/article-par-defaut.svg';
