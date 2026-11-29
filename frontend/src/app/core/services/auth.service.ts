import { Injectable, computed, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable, tap } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AuthResponse, Utilisateur } from '../models/models';

/**
 * Le jeton JWT n'est jamais accessible au JavaScript : l'API le pose dans un cookie HttpOnly,
 * que le navigateur renvoie seul à chaque appel (withCredentials, voir auth.interceptor.ts).
 * On ne garde ici que ce qui sert à l'affichage : l'utilisateur et la fin de validité de la session.
 * Ces informations ne donnent aucun droit : c'est l'API qui vérifie le cookie.
 */
const USER_KEY = 'echo_migrant_user';
const EXPIRATION_KEY = 'echo_migrant_session_fin';
/** Ancienne clé : le jeton était stocké dans le localStorage avant le passage au cookie HttpOnly. */
const ANCIENNE_CLE_JETON = 'echo_migrant_token';

@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly currentUserSignal = signal<Utilisateur | null>(this.readValidSession());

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

  changerMotDePasse(motDePasseActuel: string, nouveauMotDePasse: string): Observable<void> {
    return this.http.put<void>(`${environment.apiUrl}/auth/password`, { motDePasseActuel, nouveauMotDePasse });
  }

  /** Ferme la session ici et demande à l'API d'effacer le cookie (le JavaScript ne peut pas le faire). */
  logout(): void {
    this.clearSession();
    this.http.post<void>(`${environment.apiUrl}/auth/logout`, {}).subscribe({ error: () => {} });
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
    this.currentUserSignal.set(res.user);
  }

  private clearSession(): void {
    localStorage.removeItem(USER_KEY);
    localStorage.removeItem(EXPIRATION_KEY);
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
