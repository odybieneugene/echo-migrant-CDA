import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, TestRequest, provideHttpClientTesting } from '@angular/common/http/testing';
import { BehaviorSubject } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Article, CompteursArticles } from '../../core/models/models';
import { AdminArticlesComponent } from './admin-articles.component';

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
const COMPTEURS: CompteursArticles = { tous: 5, moi: 2, publie: 2, brouillon: 2, archive: 1, brouillonsAFinir: 2 };

function page(contenu: Article[], totalElements = contenu.length, totalPages = 1) {
  return { contenu, page: 0, taille: 20, totalElements, totalPages };
}

describe('AdminArticlesComponent (liste façon WordPress, paginée par l\'API)', () => {
  afterEach(() => localStorage.clear());

  function creer(roles: string[], params: Record<string, string> = {}) {
    localStorage.setItem('echo_migrant_user', JSON.stringify({ id: 1, nom: 'Martin', prenom: 'Camille', email: 'c@m.fr', roles }));
    localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 3_600_000));
    const parametres = new BehaviorSubject(convertToParamMap(params));
    TestBed.configureTestingModule({
      imports: [AdminArticlesComponent],
      providers: [
        provideRouter([]), provideHttpClient(withXhr()), provideHttpClientTesting(),
        { provide: ActivatedRoute, useValue: { queryParamMap: parametres.asObservable() } }
      ]
    });
    const fixture = TestBed.createComponent(AdminArticlesComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    return { fixture, composant: fixture.componentInstance, http, parametres };
  }

  /** Répond à la recherche et aux compteurs ; renvoie la requête de recherche pour inspecter ses paramètres. */
  function repondre(http: HttpTestingController, articles: Article[], total = articles.length, pages = 1): TestRequest {
    const recherche = http.expectOne((r) => r.url === `${api}/articles/admin/recherche`);
    recherche.flush(page(articles, total, pages));
    http.expectOne(`${api}/articles/admin/compteurs`).flush(COMPTEURS);
    return recherche;
  }

  it("affiche les compteurs de chaque vue donnés par l'API", () => {
    const { composant, http } = creer(['admin']);
    repondre(http, ARTICLES);
    expect([composant.compter('tous'), composant.compter('moi'), composant.compter('publie'),
      composant.compter('brouillon'), composant.compter('archive')]).toEqual([5, 2, 2, 2, 1]);
  });

  it("envoie à l'API les filtres lus dans l'adresse (page à partir de 1 dans l'adresse, de 0 pour l'API)", () => {
    const { composant, fixture, http, parametres } = creer(['admin'], { statut: 'brouillon' });
    let requete = repondre(http, [ARTICLES[2], ARTICLES[3]]);
    expect(requete.request.params.get('statut')).toBe('brouillon');
    expect(requete.request.params.get('page')).toBe('0');
    expect(composant.visibles.map((a) => a.id)).toEqual([3, 4]);

    parametres.next(convertToParamMap({ auteur: 'moi', page: '2' }));
    requete = repondre(http, [ARTICLES[0]], 21, 2);
    expect(requete.request.params.get('auteur')).toBe('moi');
    expect(requete.request.params.get('statut')).toBeNull();
    expect(requete.request.params.get('page')).toBe('1');

    parametres.next(convertToParamMap({ q: 'EDUCATION' }));
    requete = repondre(http, [ARTICLES[0]]);
    fixture.detectChanges();
    expect(requete.request.params.get('q')).toBe('EDUCATION');
    expect(fixture.nativeElement.textContent).toContain('Résultats pour');
  });

  it("rédacteur : ne peut cocher que ses articles, et l'action Supprimer n'est pas proposée", () => {
    const { composant, fixture, http } = creer(['redacteur']);
    repondre(http, ARTICLES);
    fixture.detectChanges();
    composant.basculerTout(true);
    expect([...composant.selection].sort()).toEqual([1, 4]);
    const options = Array.from(fixture.nativeElement.querySelectorAll('#action-groupee option')).map((o) => (o as HTMLOptionElement).value);
    expect(options).not.toContain('supprimer');
  });

  it('action groupée « Publier » : un appel par article, les refus sont signalés sans bloquer les autres', () => {
    const { composant, http } = creer(['journaliste']);
    repondre(http, ARTICLES);
    composant.basculer(ARTICLES[2], true);
    composant.basculer(ARTICLES[3], true);
    composant.actionGroupee = 'publie';

    composant.appliquerActionGroupee();

    const requetes = http.match((r) => r.method === 'PATCH');
    expect(requetes.map((r) => r.request.url)).toEqual([`${api}/articles/3/statut`, `${api}/articles/4/statut`]);
    expect(requetes[0].request.body).toEqual({ statut: 'publie' });
    requetes[0].flush(article(3, 'publie', 2));
    requetes[1].flush({ message: 'Accès refusé' }, { status: 403, statusText: 'Forbidden' });
    repondre(http, ARTICLES); // page et compteurs rechargés

    expect(composant.succes).toBe('1 article publié.');
    expect(composant.erreurAction).toContain('Accès refusé');
    expect(composant.selection.size).toBe(0);
  });
});
