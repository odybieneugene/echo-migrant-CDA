import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { DashboardNewsletterComponent } from './dashboard-newsletter.component';

registerLocaleData(localeFr, 'fr-FR');
const url = `${environment.apiUrl}/newsletter`;

const INSCRITS = [
  { id: 1, email: 'lea@example.com', createdAt: '2026-11-30T09:00:00' },
  { id: 2, email: 'yanis@example.com', createdAt: '2026-11-29T09:00:00' }
];

describe('DashboardNewsletterComponent (paginé par l\'API)', () => {
  function creer(params: Record<string, string> = {}) {
    TestBed.configureTestingModule({
      imports: [DashboardNewsletterComponent],
      providers: [
        provideRouter([]), provideHttpClient(withXhr()), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: new BehaviorSubject(convertToParamMap(params)).asObservable() } }
      ]
    });
    const fixture = TestBed.createComponent(DashboardNewsletterComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    return { fixture, composant: fixture.componentInstance, http };
  }

  it("envoie la recherche et la page à l'API (page à partir de 1 dans l'adresse, de 0 pour l'API)", () => {
    const { fixture, composant, http } = creer({ q: 'lea', page: '3' });
    const requete = http.expectOne((r) => r.url === url);
    expect(requete.request.params.get('q')).toBe('lea');
    expect(requete.request.params.get('page')).toBe('2');
    requete.flush({ contenu: [INSCRITS[0]], page: 2, taille: 20, totalElements: 41, totalPages: 3 });
    fixture.detectChanges();

    expect(composant.total).toBe(41);
    expect(fixture.nativeElement.textContent).toContain('lea@example.com');
    expect(fixture.nativeElement.textContent).toContain('Page 3 sur 3');
  });

  it('désinscription : appel DELETE puis liste rechargée', () => {
    const { composant, http } = creer();
    http.expectOne((r) => r.url === url).flush({ contenu: INSCRITS, page: 0, taille: 20, totalElements: 2, totalPages: 1 });
    spyOn(window, 'confirm').and.returnValue(true);

    composant.desinscrire(INSCRITS[0]);

    http.expectOne({ method: 'DELETE', url: `${url}/1` }).flush(null);
    http.expectOne((r) => r.method === 'GET' && r.url === url)
      .flush({ contenu: [INSCRITS[1]], page: 0, taille: 20, totalElements: 1, totalPages: 1 });
    expect(composant.inscriptions.map((i) => i.id)).toEqual([2]);
    http.verify();
  });
});
