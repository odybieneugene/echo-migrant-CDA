import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { environment } from '../../../environments/environment';
import { authInterceptor } from './auth.interceptor';

const API = environment.apiUrl;
const UTILISATEUR = { id: 1, nom: 'N', prenom: 'P', email: 'a@b.fr', roles: ['admin'] };

/** Simule une session ouverte ; finAcces = fin du jeton d'accès (ms depuis 1970). */
function sessionOuverte(finAcces: number): void {
  localStorage.setItem('echo_migrant_user', JSON.stringify(UTILISATEUR));
  localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 86_400_000));
  localStorage.setItem('echo_migrant_acces_fin', String(finAcces));
}

const reponseRafraichissement = () =>
  ({ user: UTILISATEUR, expiration: Date.now() + 86_400_000, expirationAcces: Date.now() + 900_000 });

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let navigation: jasmine.Spy;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withXhr(), withInterceptors([authInterceptor])),
        provideHttpClientTesting()
      ]
    });
  });

  /** Injecté après la préparation du localStorage : AuthService lit la session à sa création. */
  function demarrer(): void {
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    navigation = spyOn(TestBed.inject(Router), 'navigate').and.resolveTo(true);
  }

  afterEach(() => {
    backend.verify();
    localStorage.clear();
  });

  it('appel à l\'API : cookie joint (withCredentials), en-tête anti-CSRF, aucun Authorization', () => {
    demarrer();
    http.put(`${API}/articles/1`, {}).subscribe();

    const requete = backend.expectOne(`${API}/articles/1`);
    expect(requete.request.withCredentials).toBeTrue();
    expect(requete.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(requete.request.headers.has('Authorization')).toBeFalse();
    requete.flush({});
  });

  it('appel vers un autre serveur : pas de cookie de session', () => {
    demarrer();
    http.get('https://exemple.org/donnees').subscribe();

    const requete = backend.expectOne('https://exemple.org/donnees');
    expect(requete.request.withCredentials).toBeFalse();
    expect(requete.request.headers.has('X-Requested-With')).toBeFalse();
    requete.flush({});
  });

  it('401 alors que connecté : rafraîchit la session puis rejoue la requête', () => {
    sessionOuverte(Date.now() + 600_000);
    demarrer();
    let resultat: unknown;
    http.get(`${API}/utilisateurs`).subscribe((r) => (resultat = r));

    backend.expectOne(`${API}/utilisateurs`).flush(null, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne(`${API}/auth/refresh`).flush(reponseRafraichissement());
    backend.expectOne(`${API}/utilisateurs`).flush([{ id: 1 }]);

    expect(resultat).toEqual([{ id: 1 }]);
    expect(localStorage.getItem('echo_migrant_user')).not.toBeNull();
  });

  it('rafraîchissement refusé : session terminée et erreur transmise', () => {
    sessionOuverte(Date.now() + 600_000);
    demarrer();
    let statut = 0;
    http.get(`${API}/utilisateurs`).subscribe({ error: (e) => (statut = e.status) });

    backend.expectOne(`${API}/utilisateurs`).flush(null, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne(`${API}/auth/refresh`).flush(null, { status: 401, statusText: 'Unauthorized' });
    backend.expectOne(`${API}/auth/logout`).flush(null);

    expect(statut).toBe(401);
    expect(localStorage.getItem('echo_migrant_user')).toBeNull();
    expect(navigation).toHaveBeenCalledWith(['/login'], { queryParams: { session: 'expiree' } });
  });

  it('jeton d\'accès sur le point d\'expirer : rafraîchi AVANT d\'envoyer la requête', () => {
    sessionOuverte(Date.now() + 5_000);
    demarrer();
    http.get(`${API}/articles/7`).subscribe();

    backend.expectNone(`${API}/articles/7`);
    backend.expectOne(`${API}/auth/refresh`).flush(reponseRafraichissement());
    backend.expectOne(`${API}/articles/7`).flush({});
  });

  it('plusieurs requêtes au moment de l\'expiration : un seul rafraîchissement', () => {
    sessionOuverte(Date.now() + 5_000);
    demarrer();
    http.get(`${API}/articles/1`).subscribe();
    http.get(`${API}/articles/2`).subscribe();

    backend.expectOne(`${API}/auth/refresh`).flush(reponseRafraichissement());
    backend.expectOne(`${API}/articles/1`).flush({});
    backend.expectOne(`${API}/articles/2`).flush({});
  });

  it('401 sur /auth/login (mauvais identifiants) : pas de rafraîchissement', () => {
    sessionOuverte(Date.now() + 600_000);
    demarrer();
    let statut = 0;
    http.post(`${API}/auth/login`, {}).subscribe({ error: (e) => (statut = e.status) });

    backend.expectOne(`${API}/auth/login`).flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(statut).toBe(401);
    backend.expectNone(`${API}/auth/refresh`);
  });
});
