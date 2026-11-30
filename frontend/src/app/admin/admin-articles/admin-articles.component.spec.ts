import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Article } from '../../core/models/models';
import { AdminArticlesComponent } from './admin-articles.component';
import { correspond } from '../outils';

registerLocaleData(localeFr, 'fr-FR');
const api = environment.apiUrl;

function article(id: number, statut: string | null, auteurId: number, titre = `Article ${id}`): Article {
  return {
    id, titre, estEnVedette: false, tagsSeo: [], auteurId, auteurNomComplet: auteurId === 1 ? 'Camille Martin' : 'Yanis Benali',
    statut: statut ? { id: 1, nom: statut } : undefined, createdAt: '2026-11-20T10:00:00', updatedAt: '2026-11-20T10:00:00'
  } as Article;
}

const ARTICLES = [
  article(1, 'publie', 1, 'Éducation des enfants exilés'),
  article(2, 'publie', 2),
  article(3, 'brouillon', 2),
  article(4, null, 1),
  article(5, 'archive', 2)
];

describe('AdminArticlesComponent (liste façon WordPress)', () => {
  afterEach(() => localStorage.clear());

  function creer(roles: string[], params: Record<string, string> = {}) {
    localStorage.setItem('echo_migrant_user', JSON.stringify({ id: 1, nom: 'Martin', prenom: 'Camille', email: 'c@m.fr', roles }));
    localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 3_600_000));
    const parametres = new BehaviorSubject(convertToParamMap(params));
    TestBed.configureTestingModule({
      imports: [AdminArticlesComponent],
      providers: [
        provideRouter([]), provideHttpClient(), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: parametres.asObservable() } }
      ]
    });
    const fixture = TestBed.createComponent(AdminArticlesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne(`${api}/articles/admin`).flush(ARTICLES);
    fixture.detectChanges();
    return { fixture, composant: fixture.componentInstance, http, parametres };
  }

  it('recherche sans accents ni majuscules', () => {
    expect(correspond('education enfants', 'Éducation des enfants exilés')).toBeTrue();
    expect(correspond('reportage', 'Éducation des enfants exilés')).toBeFalse();
  });

  it('compte chaque vue ; un article sans statut compte comme brouillon', () => {
    const { composant } = creer(['admin']);
    expect([composant.compter('tous'), composant.compter('moi'), composant.compter('publie'),
      composant.compter('brouillon'), composant.compter('archive')]).toEqual([5, 2, 2, 2, 1]);
  });

  it("filtre par statut, « Mes articles » et recherche lus dans l'adresse", () => {
    const { composant, fixture, parametres } = creer(['admin'], { statut: 'brouillon' });
    expect(composant.visibles.map((a) => a.id)).toEqual([3, 4]);

    parametres.next(convertToParamMap({ auteur: 'moi' }));
    expect(composant.visibles.map((a) => a.id)).toEqual([1, 4]);

    parametres.next(convertToParamMap({ q: 'EDUCATION' }));
    fixture.detectChanges();
    expect(composant.visibles.map((a) => a.id)).toEqual([1]);
    expect(fixture.nativeElement.textContent).toContain('Résultats pour');
  });

  it("rédacteur : ne peut cocher que ses articles, et l'action Supprimer n'est pas proposée", () => {
    const { composant, fixture } = creer(['redacteur']);
    composant.basculerTout(true);
    expect([...composant.selection].sort()).toEqual([1, 4]);
    const options = Array.from(fixture.nativeElement.querySelectorAll('#action-groupee option')).map((o) => (o as HTMLOptionElement).value);
    expect(options).not.toContain('supprimer');
  });

  it('action groupée « Publier » : un appel par article, les refus sont signalés sans bloquer les autres', () => {
    const { composant, http } = creer(['journaliste']);
    composant.basculer(ARTICLES[2], true);
    composant.basculer(ARTICLES[3], true);
    composant.actionGroupee = 'publie';

    composant.appliquerActionGroupee();

    const requetes = http.match((r) => r.method === 'PATCH');
    expect(requetes.map((r) => r.request.url)).toEqual([`${api}/articles/3/statut`, `${api}/articles/4/statut`]);
    expect(requetes[0].request.body).toEqual({ statut: 'publie' });
    requetes[0].flush(article(3, 'publie', 2));
    requetes[1].flush({ message: 'Accès refusé' }, { status: 403, statusText: 'Forbidden' });
    http.expectOne(`${api}/articles/admin`).flush(ARTICLES); // liste rechargée

    expect(composant.succes).toBe('1 article publié.');
    expect(composant.erreurAction).toContain('Accès refusé');
    expect(composant.selection.size).toBe(0);
  });
});
