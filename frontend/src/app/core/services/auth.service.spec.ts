import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { AuthService } from './auth.service';

const UTILISATEUR = { id: 1, nom: 'N', prenom: 'P', email: 'a@b.fr', roles: ['journaliste'] };

describe('AuthService', () => {
  afterEach(() => localStorage.clear());

  function creerService(): { service: AuthService; http: HttpTestingController } {
    TestBed.configureTestingModule({ providers: [provideHttpClient(withXhr()), provideHttpClientTesting()] });
    return { service: TestBed.inject(AuthService), http: TestBed.inject(HttpTestingController) };
  }

  describe('estEncoreValide', () => {
    it('fin de session dans une heure -> valide', () => {
      expect(AuthService.estEncoreValide(Date.now() + 3_600_000)).toBeTrue();
    });

    it('fin de session dépassée -> invalide', () => {
      expect(AuthService.estEncoreValide(Date.now() - 60_000)).toBeFalse();
    });

    it('date illisible -> invalide', () => {
      expect(AuthService.estEncoreValide(Number('pas-une-date'))).toBeFalse();
    });
  });

  it('au démarrage, une session expirée est retirée du stockage', () => {
    localStorage.setItem('echo_migrant_user', JSON.stringify({ ...UTILISATEUR, roles: ['admin'] }));
    localStorage.setItem('echo_migrant_session_fin', String(Date.now() - 60_000));

    const { service } = creerService();

    expect(service.isLoggedIn()).toBeFalse();
    expect(service.currentUser()).toBeNull();
    expect(service.hasRole('admin')).toBeFalse();
    expect(localStorage.getItem('echo_migrant_user')).toBeNull();
  });

  it('au démarrage, une session valide reste ouverte', () => {
    localStorage.setItem('echo_migrant_user', JSON.stringify(UTILISATEUR));
    localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 3_600_000));

    const { service } = creerService();

    expect(service.isLoggedIn()).toBeTrue();
    expect(service.hasRole('journaliste')).toBeTrue();
    expect(service.hasRole('admin')).toBeFalse();
  });

  it('un ancien jeton laissé dans le localStorage est supprimé au démarrage', () => {
    localStorage.setItem('echo_migrant_token', 'ancien.jeton.jwt');

    creerService();

    expect(localStorage.getItem('echo_migrant_token')).toBeNull();
  });

  it('la connexion ne stocke aucun jeton, seulement l\'utilisateur et la fin de session', () => {
    const { service, http } = creerService();
    const fin = Date.now() + 3_600_000;

    service.login({ email: 'a@b.fr', password: 'x' }).subscribe();
    http.expectOne(`${environment.apiUrl}/auth/login`).flush({ user: UTILISATEUR, expiration: fin, expirationAcces: Date.now() + 900_000 });

    expect(service.isLoggedIn()).toBeTrue();
    expect(localStorage.getItem('echo_migrant_session_fin')).toBe(String(fin));
    expect(Object.keys(localStorage).some((cle) => cle.includes('token'))).toBeFalse();
    http.verify();
  });

  it("plusieurs rafraîchissements simultanés ne font qu'un seul appel à l'API", () => {
    const { service, http } = creerService();
    let reponses = 0;

    service.rafraichir().subscribe(() => reponses++);
    service.rafraichir().subscribe(() => reponses++);
    const fin = Date.now() + 900_000;
    http.expectOne(`${environment.apiUrl}/auth/refresh`)
      .flush({ user: UTILISATEUR, expiration: Date.now() + 86_400_000, expirationAcces: fin });

    expect(reponses).toBe(2);
    expect(localStorage.getItem('echo_migrant_acces_fin')).toBe(String(fin));
    expect(service.accesBientotExpire()).toBeFalse();
    http.verify();
  });

  it('accès qui expire dans moins de 30 s, ou date inconnue -> à rafraîchir', () => {
    const { service } = creerService();
    localStorage.setItem('echo_migrant_acces_fin', String(Date.now() + 10_000));
    expect(service.accesBientotExpire()).toBeTrue();
    localStorage.removeItem('echo_migrant_acces_fin');
    expect(service.accesBientotExpire()).toBeTrue();
  });

  it('la déconnexion ferme la session et demande à l\'API d\'effacer le cookie', () => {
    localStorage.setItem('echo_migrant_user', JSON.stringify(UTILISATEUR));
    localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 3_600_000));
    const { service, http } = creerService();

    service.logout();

    expect(service.isLoggedIn()).toBeFalse();
    expect(localStorage.getItem('echo_migrant_user')).toBeNull();
    const requete = http.expectOne(`${environment.apiUrl}/auth/logout`);
    expect(requete.request.method).toBe('POST');
    requete.flush(null);
    http.verify();
  });
});
