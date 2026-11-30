import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { AdminCommentairesComponent } from './admin-commentaires.component';

registerLocaleData(localeFr, 'fr-FR');
const api = environment.apiUrl;

const COMMENTAIRES = [
  { id: 1, contenu: 'Très beau reportage', articleId: 7, utilisateurId: 2, utilisateurNomComplet: 'Léa Durand', createdAt: '2026-11-30T09:00:00' },
  { id: 2, contenu: 'Merci pour cet article', articleId: 8, utilisateurId: 3, utilisateurNomComplet: 'Yanis Benali', createdAt: '2026-11-29T09:00:00' }
];

describe('AdminCommentairesComponent', () => {
  function creer(params: Record<string, string> = {}) {
    const parametres = new BehaviorSubject(convertToParamMap(params));
    TestBed.configureTestingModule({
      imports: [AdminCommentairesComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: parametres.asObservable() } }
      ]
    });
    const fixture = TestBed.createComponent(AdminCommentairesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(`${api}/commentaires`).flush(COMMENTAIRES);
    http.expectOne(`${api}/articles/admin`).flush([{ id: 7, titre: 'Familles réfugiées' }]);
    fixture.detectChanges();
    return { fixture, composant: fixture.componentInstance, http };
  }

  it("affiche le titre de l'article commenté et cherche aussi dans ce titre", () => {
    const { fixture, composant } = creer({ q: 'familles' });
    expect(composant.filtres.map((c) => c.id)).toEqual([1]);
    expect(fixture.nativeElement.textContent).toContain('Familles réfugiées');
    expect(composant.titreArticle(8)).toBe('Article n° 8');
  });

  it('suppression groupée : seuls les commentaires vraiment supprimés disparaissent', () => {
    const { composant, http } = creer();
    spyOn(window, 'confirm').and.returnValue(true);
    composant.basculerTout(true);

    composant.supprimerSelection();

    http.expectOne({ method: 'DELETE', url: `${api}/commentaires/1` }).flush(null);
    http.expectOne({ method: 'DELETE', url: `${api}/commentaires/2` }).flush({}, { status: 500, statusText: 'Erreur' });
    expect(composant.commentaires.map((c) => c.id)).toEqual([2]);
    expect(composant.succes).toBe('1 commentaire supprimé.');
    expect(composant.erreurAction).toContain("n'a pas pu être supprimé");
  });
});
