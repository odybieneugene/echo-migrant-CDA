import { TestBed } from '@angular/core/testing';
import { registerLocaleData } from '@angular/common';
import localeFr from '@angular/common/locales/fr';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { Article } from '../../core/models/models';
import { ArticleService } from '../../core/services/article.service';
import { AdminAccueilComponent, compterParStatut } from './admin-accueil.component';

const api = environment.apiUrl;
registerLocaleData(localeFr, 'fr-FR'); // comme app.config.ts

function article(id: number, statut: string | null, auteurId = 1): Article {
  return {
    id, titre: `Article ${id}`, estEnVedette: false, tagsSeo: [], auteurId,
    statut: statut ? { id: 1, nom: statut } : undefined,
    createdAt: `2026-11-${String(id).padStart(2, '0')}T10:00:00`, updatedAt: `2026-11-${String(id).padStart(2, '0')}T10:00:00`
  } as Article;
}

describe('AdminAccueilComponent (tableau de bord)', () => {
  afterEach(() => localStorage.clear());

  function creer(roles: string[]) {
    localStorage.setItem('echo_migrant_user', JSON.stringify({ id: 1, nom: 'Martin', prenom: 'Camille', email: 'c@m.fr', roles }));
    localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 3_600_000));
    TestBed.configureTestingModule({
      imports: [AdminAccueilComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    });
    const fixture = TestBed.createComponent(AdminAccueilComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    return { fixture, http };
  }

  it('compte les articles par statut ; sans statut = brouillon', () => {
    expect(compterParStatut([article(1, 'publie'), article(2, 'publie'), article(3, 'brouillon'), article(4, null), article(5, 'archive')]))
      .toEqual({ publie: 2, brouillon: 2, archive: 1 });
  });

  it("rédacteur : seuls les articles sont demandés (pas les chiffres réservés à l'admin)", () => {
    const { fixture, http } = creer(['redacteur']);
    http.expectOne(`${api}/articles/admin`).flush([article(1, 'publie'), article(2, 'brouillon', 1), article(3, 'brouillon', 99)]);
    http.verify(); // aucune requête vers commentaires, utilisateurs ou newsletter
    fixture.detectChanges();

    const texte: string = fixture.nativeElement.textContent;
    expect(texte).toContain('1 article publié');
    expect(texte).not.toContain('inscrit');
    // « Vos brouillons récents » : seulement les siens
    expect(fixture.componentInstance.mesBrouillons.map((a) => a.id)).toEqual([2]);
  });

  it('admin : chiffres complets et commentaires récents avec le titre de l\'article', () => {
    const { fixture, http } = creer(['admin']);
    http.expectOne(`${api}/articles/admin`).flush([article(7, 'publie')]);
    http.expectOne(`${api}/commentaires`).flush([
      { id: 1, contenu: 'Bravo', articleId: 7, utilisateurId: 2, utilisateurNomComplet: 'Léa Durand', createdAt: '2026-11-30T09:00:00' }
    ]);
    http.expectOne(`${api}/utilisateurs`).flush([{}, {}, {}]);
    http.expectOne(`${api}/newsletter`).flush([{}, {}]);
    fixture.detectChanges();

    const texte: string = fixture.nativeElement.textContent;
    expect(texte).toContain('1 commentaire');
    expect(texte).toContain('3 comptes');
    expect(texte).toContain('2 inscrits à la newsletter');
    expect(texte).toContain('Léa Durand sur');
    expect(texte).toContain('Article 7');
  });

  it("brouillon rapide : titre obligatoire, puis création d'un article sans statut (brouillon côté API)", () => {
    const { fixture, http } = creer(['journaliste']);
    http.expectOne(`${api}/articles/admin`).flush([]);
    const composant = fixture.componentInstance;

    composant.enregistrerBrouillon();
    http.expectNone({ method: 'POST', url: `${api}/articles` });

    const creation = spyOn(TestBed.inject(ArticleService), 'create').and.callThrough();
    composant.brouillonRapide.setValue({ titre: '  Idée de reportage ', contenu: 'Notes' });
    composant.enregistrerBrouillon();
    expect(creation).toHaveBeenCalledWith({ titre: 'Idée de reportage', contenu: 'Notes' });
    const requete = http.expectOne({ method: 'POST', url: `${api}/articles` });
    requete.flush(article(20, 'brouillon', 1));

    expect(composant.messageBrouillon?.type).toBe('success');
    expect(composant.mesBrouillons.map((a) => a.id)).toEqual([20]);
    expect(composant.brouillonRapide.controls.titre.value).toBe('');
    http.verify();
  });
});
