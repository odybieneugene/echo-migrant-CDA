import { Injectable, computed, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, finalize, shareReplay, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthResponse, Utilisateur } from '../models/models';

/**
 * Les jetons ne sont jamais accessibles au JavaScript : l'API les pose dans des cookies HttpOnly,
 * que le navigateur renvoie seul à chaque appel (withCredentials, voir auth.interceptor.ts).
 * - jeton d'accès : 15 minutes ;
 * - jeton de rafraîchissement : prolonge la session (7 jours au plus) sans redemander le mot de passe.
 * On ne garde ici que ce qui sert à l'affichage et au bon moment du rafraîchissement : l'utilisateur,
 * la fin de la session et la fin du jeton d'accès. Ces informations ne donnent aucun droit.
 */
const USER_KEY = 'echo_migrant_user';
const EXPIRATION_KEY = 'echo_migrant_session_fin';
const EXPIRATION_ACCES_KEY = 'echo_migrant_acces_fin';
/** Ancienne clé : le jeton était stocké dans le localStorage avant le passage au cookie HttpOnly. */
const ANCIENNE_CLE_JETON = 'echo_migrant_token';
/** On rafraîchit un peu avant la fin du jeton d'accès, pour ne pas envoyer une requête qui échouerait. */
const MARGE_RAFRAICHISSEMENT_MS = 30_000;

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly currentUserSignal = signal<Utilisateur | null>(this.readValidSession());
  /** Rafraîchissement en cours, partagé : dix requêtes simultanées ne déclenchent qu'un seul appel. */
  private rafraichissementEnCours: Observable<AuthResponse> | null = null;

  readonly currentUser = computed(() => this.currentUserSignal());
  readonly isLoggedIn = computed(() => !!this.currentUserSignal());

  constructor(private http: HttpClient) {}

  register(payload: { nom: string; prenom: string; email: string; password: string }): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/auth/register`, payload)
      .pipe(tap((res) => this.setSession(res)));
  }

  login(payload: { email: string; password: string }): Observable<AuthResponse> {
    return this.http.post<AuthResponse>(`${environment.apiUrl}/auth/login`, payload)
      .pipe(tap((res) => this.setSession(res)));
  }

  /** Nouveau jeton d'accès contre le jeton de rafraîchissement (tous deux dans des cookies). */
  rafraichir(): Observable<AuthResponse> {
    if (!this.rafraichissementEnCours) {
      this.rafraichissementEnCours = this.http.post<AuthResponse>(`${environment.apiUrl}/auth/refresh`, {}).pipe(
        tap((res) => this.setSession(res)),
        finalize(() => (this.rafraichissementEnCours = null)),
        shareReplay(1)
      );
    }
    return this.rafraichissementEnCours;
  }

  /**
   * Vrai si le jeton d'accès expire dans moins de 30 secondes. Lu dans le localStorage à chaque
   * fois : un autre onglet a pu rafraîchir la session entre-temps.
   */
  accesBientotExpire(): boolean {
    const fin = Number(localStorage.getItem(EXPIRATION_ACCES_KEY));
    return !Number.isFinite(fin) || fin - Date.now() < MARGE_RAFRAICHISSEMENT_MS;
  }

  changerMotDePasse(motDePasseActuel: string, nouveauMotDePasse: string): Observable<void> {
    return this.http.put<void>(`${environment.apiUrl}/auth/password`, { motDePasseActuel, nouveauMotDePasse });
  }

  /** Envoie un lien de réinitialisation (même réponse que l'email ait un compte ou non). */
  motDePasseOublie(email: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${environment.apiUrl}/auth/mot-de-passe-oublie`, { email });
  }

  /** Nouveau mot de passe grâce au lien reçu ; toutes les sessions sont fermées côté API. */
  reinitialiserMotDePasse(jeton: string, nouveauMotDePasse: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${environment.apiUrl}/auth/reinitialiser-mot-de-passe`,
      { jeton, nouveauMotDePasse }).pipe(tap(() => this.clearSession()));
  }

  /** Confirme l'adresse email (lien reçu à l'inscription), puis met à jour l'utilisateur affiché s'il est connecté. */
  verifierEmail(jeton: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${environment.apiUrl}/auth/verifier-email`, { jeton }).pipe(
      tap(() => {
        const user = this.currentUserSignal();
        if (user) {
          this.mettreAJourUtilisateur({ ...user, emailVerifie: true });
        }
      })
    );
  }

  renvoyerVerification(): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${environment.apiUrl}/compte/verification-email`, {});
  }

  /** Supprime son compte (mot de passe redemandé) ; l'API efface les cookies, on oublie la session ici. */
  supprimerMonCompte(motDePasse: string): Observable<void> {
    return this.http.delete<void>(`${environment.apiUrl}/compte`, { body: { motDePasse } })
      .pipe(tap(() => this.clearSession()));
  }

  /** Ferme la session ici et demande à l'API de la révoquer et d'effacer les cookies. */
  logout(): void {
    this.clearSession();
    this.http.post<void>(`${environment.apiUrl}/auth/logout`, {}).subscribe({ error: () => {} });
  }

  /** Remplace l'utilisateur affiché (ex. nouvelle photo de profil), sans toucher à la session. */
  mettreAJourUtilisateur(user: Utilisateur): void {
    if (!this.currentUserSignal()) {
      return;
    }
    localStorage.setItem(USER_KEY, JSON.stringify(user));
    this.currentUserSignal.set(user);
  }

  hasRole(role: string): boolean {
    const user = this.currentUserSignal();
    return !!user?.roles?.some((r) => r.toLowerCase() === role.toLowerCase());
  }

  hasAnyRole(roles: string[]): boolean {
    return roles.some((r) => this.hasRole(r));
  }

  private setSession(res: AuthResponse): void {
    localStorage.setItem(USER_KEY, JSON.stringify(res.user));
    localStorage.setItem(EXPIRATION_KEY, String(res.expiration));
    localStorage.setItem(EXPIRATION_ACCES_KEY, String(res.expirationAcces));
    this.currentUserSignal.set(res.user);
  }

  private clearSession(): void {
    localStorage.removeItem(USER_KEY);
    localStorage.removeItem(EXPIRATION_KEY);
    localStorage.removeItem(EXPIRATION_ACCES_KEY);
    this.currentUserSignal.set(null);
  }

  /** Utilisateur stocké si la session n'a pas expiré ; sinon le stockage est nettoyé. */
  private readValidSession(): Utilisateur | null {
    localStorage.removeItem(ANCIENNE_CLE_JETON);
    const fin = Number(localStorage.getItem(EXPIRATION_KEY));
    const raw = localStorage.getItem(USER_KEY);
    if (!raw || !AuthService.estEncoreValide(fin)) {
      localStorage.removeItem(USER_KEY);
      localStorage.removeItem(EXPIRATION_KEY);
      localStorage.removeItem(EXPIRATION_ACCES_KEY);
      return null;
    }
    try {
      return JSON.parse(raw) as Utilisateur;
    } catch {
      return null;
    }
  }

  /** Vrai si la date de fin (millisecondes depuis 1970) est un nombre et n'est pas dépassée. */
  static estEncoreValide(fin: number): boolean {
    return Number.isFinite(fin) && fin > Date.now();
  }
}
