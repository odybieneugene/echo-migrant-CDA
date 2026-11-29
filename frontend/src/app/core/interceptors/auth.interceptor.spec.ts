import { TestBed } from '@angular/core/testing';
import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { provideRouter } from '@angular/router';
import { environment } from '../../../environments/environment';
import { authInterceptor } from './auth.interceptor';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting()
      ]
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => {
    backend.verify();
    localStorage.clear();
  });

  it('appel à l\'API : cookie joint (withCredentials), en-tête anti-CSRF, aucun Authorization', () => {
    http.put(`${environment.apiUrl}/articles/1`, {}).subscribe();

    const requete = backend.expectOne(`${environment.apiUrl}/articles/1`);
    expect(requete.request.withCredentials).toBeTrue();
    expect(requete.request.headers.get('X-Requested-With')).toBe('XMLHttpRequest');
    expect(requete.request.headers.has('Authorization')).toBeFalse();
    requete.flush({});
  });

  it('appel vers un autre serveur : pas de cookie de session', () => {
    http.get('https://exemple.org/donnees').subscribe();

    const requete = backend.expectOne('https://exemple.org/donnees');
    expect(requete.request.withCredentials).toBeFalse();
    expect(requete.request.headers.has('X-Requested-With')).toBeFalse();
    requete.flush({});
  });
});
