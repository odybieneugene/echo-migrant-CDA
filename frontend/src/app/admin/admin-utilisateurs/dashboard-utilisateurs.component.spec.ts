import { TestBed } from '@angular/core/testing';
import { provideHttpClient, withXhr } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { environment } from '../../../environments/environment';
import { DashboardUtilisateursComponent } from './dashboard-utilisateurs.component';

function page(contenu: object[]) {
  return { contenu, page: 0, taille: 20, totalElements: contenu.length, totalPages: 1 };
}

describe('DashboardUtilisateursComponent : ajouter une personne', () => {
  const url = `${environment.apiUrl}/utilisateurs`;

  function creer() {
    TestBed.configureTestingModule({
      imports: [DashboardUtilisateursComponent],
      providers: [provideHttpClient(withXhr()), provideHttpClientTesting()]
    });
    const fixture = TestBed.createComponent(DashboardUtilisateursComponent);
    const http = TestBed.inject(HttpTestingController);
    fixture.detectChanges();
    http.expectOne((r) => r.url === url).flush(page([]));
    return { composant: fixture.componentInstance, http };
  }

  it("mot de passe de moins de 12 caractères : rien n'est envoyé à l'API", () => {
    const { composant, http } = creer();
    composant.ouvrirFormulaire();
    composant.nouveauCompte.setValue({ prenom: 'Alex', nom: 'Martin', email: 'alex@example.com', role: 'redacteur', password: 'court' });

    composant.creerCompte();

    http.expectNone({ method: 'POST', url });
    expect(composant.nouveauCompte.controls.password.touched).toBeTrue();
    http.verify();
  });

  it('formulaire valide : le compte est créé (espaces retirés), puis la liste est rechargée', () => {
    const { composant, http } = creer();
    composant.ouvrirFormulaire();
    composant.nouveauCompte.setValue({ prenom: ' Alex ', nom: 'Martin', email: ' alex@example.com ', role: 'journaliste', password: 'depart-mdp-2026' });

    composant.creerCompte();

    const requete = http.expectOne({ method: 'POST', url });
    expect(requete.request.body).toEqual({ prenom: 'Alex', nom: 'Martin', email: 'alex@example.com', role: 'journaliste', password: 'depart-mdp-2026' });
    const cree = { id: 7, prenom: 'Alex', nom: 'Martin', email: 'alex@example.com', roles: ['journaliste'] };
    requete.flush(cree);
    http.expectOne((r) => r.method === 'GET' && r.url === url).flush(page([cree]));

    expect(composant.utilisateurs.map((u) => u.id)).toEqual([7]);
    expect(composant.total).toBe(1);
    expect(composant.formulaireOuvert).toBeFalse();
    expect(composant.message?.type).toBe('success');
    http.verify();
  });
});
