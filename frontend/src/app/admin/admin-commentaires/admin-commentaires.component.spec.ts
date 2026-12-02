import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Commentaire } from '../../core/models/models';
import { AdminCommentairesComponent } from './admin-commentaires.component';

registerLocaleData(localeFr, 'fr-FR');
const api = environment.apiUrl;

const COMMENTAIRES: Commentaire[] = [
  { id: 1, contenu: 'Très beau reportage', articleId: 7, articleTitre: 'Familles réfugiées', utilisateurId: 2,
    utilisateurNomComplet: 'Léa Durand', createdAt: '2026-11-30T09:00:00' },
  { id: 2, contenu: 'Merci pour cet article', articleId: 8, utilisateurId: 3, utilisateurNomComplet: 'Yanis Benali',
    createdAt: '2026-11-29T09:00:00' }
];

function page(contenu: Commentaire[]) {
  return { contenu, page: 0, taille: 20, totalElements: contenu.length, totalPages: 1 };
}

describe('AdminCommentairesComponent', () => {
  function creer(params: Record<string, string> = {}) {
    const parametres = new BehaviorSubject(convertToParamMap(params));
    TestBed.configureTestingModule({
      imports: [AdminCommentairesComponent],
      providers: [
        provideRouter([]), provideHttpClient(withXhr()), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: parametres.asObservable() } }
      ]
    });
    const fixture = TestBed.createComponent(AdminCommentairesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    return { fixture, composant: fixture.componentInstance, http };
  }

  it("envoie la recherche à l'API et affiche le titre de l'article commenté", () => {
    const { fixture, composant, http } = creer({ q: 'familles', page: '2' });
    const requete = http.expectOne((r) => r.url === `${api}/commentaires`);
    expect(requete.request.params.get('q')).toBe('familles');
    expect(requete.request.params.get('page')).toBe('1');
    requete.flush(page([COMMENTAIRES[0]]));
    fixture.detectChanges();

    expect(fixture.nativeElement.textContent).toContain('Familles réfugiées');
    expect(composant.titreArticle(COMMENTAIRES[1])).toBe('Article n° 8');
  });

  it('suppression groupée : un appel par commentaire, les échecs sont signalés, la liste est rechargée', () => {
    const { composant, http } = creer();
    http.expectOne((r) => r.url === `${api}/commentaires`).flush(page(COMMENTAIRES));
    spyOn(window, 'confirm').and.returnValue(true);
    composant.basculerTout(true);

    composant.supprimerSelection();

    http.expectOne({ method: 'DELETE', url: `${api}/commentaires/1` }).flush(null);
    http.expectOne({ method: 'DELETE', url: `${api}/commentaires/2` }).flush({}, { status: 500, statusText: 'Erreur' });
    http.expectOne((r) => r.method === 'GET' && r.url === `${api}/commentaires`).flush(page([COMMENTAIRES[1]]));
    expect(composant.commentaires.map((c) => c.id)).toEqual([2]);
    expect(composant.succes).toBe('1 commentaire supprimé.');
    expect(composant.erreurAction).toContain("n'a pas pu être supprimé");
  });
});
