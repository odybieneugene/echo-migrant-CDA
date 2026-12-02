import { environment } from '../../../environments/environment';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router, UrlTree } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { AdminLayoutComponent } from './admin-layout.component';
import { AppComponent } from '../../app.component';
import { adminGuard } from '../../core/guards/admin.guard';

function connecter(roles: string[]): void {
  localStorage.setItem('echo_migrant_user', JSON.stringify({ id: 1, nom: 'Martin', prenom: 'Camille', email: 'c@m.fr', roles }));
  localStorage.setItem('echo_migrant_session_fin', String(Date.now() + 3_600_000));
}

describe('Administration façon WordPress', () => {
  afterEach(() => localStorage.clear());

  function creer(roles: string[]) {
    connecter(roles);
    TestBed.configureTestingModule({
      imports: [AdminLayoutComponent],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()]
    });
    const fixture = TestBed.createComponent(AdminLayoutComponent);
    fixture.detectChanges();
    return fixture;
  }

  const liensDuMenu = (element: HTMLElement) =>
    Array.from(element.querySelectorAll('#adm-menu > ul > li > a')).map((a) => a.textContent?.trim());

  it("l'espace admin est reconnu à son adresse (menu public masqué)", () => {
    expect(AppComponent.estAdmin('/dashboard')).toBeTrue();
    expect(AppComponent.estAdmin('/dashboard/articles/3')).toBeTrue();
    expect(AppComponent.estAdmin('/dashboard?x=1')).toBeTrue();
    expect(AppComponent.estAdmin('/dashboards')).toBeFalse();
    expect(AppComponent.estAdmin('/actualites')).toBeFalse();
  });

  it("admin : le menu propose Utilisateurs et Newsletter ; la barre dit « Bonjour »", () => {
    const element: HTMLElement = creer(['admin']).nativeElement;
    expect(liensDuMenu(element)).toEqual(['Tableau de bord', 'Articles', 'Commentaires', 'Utilisateurs', 'Newsletter', 'Profil', 'Voir le site']);
    expect(element.querySelector('.adm-barre')?.textContent).toContain('Bonjour, Camille Martin');
  });

  it("rédacteur : ni Utilisateurs ni Newsletter dans le menu", () => {
    const element: HTMLElement = creer(['redacteur']).nativeElement;
    expect(liensDuMenu(element)).toEqual(['Tableau de bord', 'Articles', 'Profil', 'Voir le site']); // ni Commentaires
  });

  it('pastille des brouillons : tous pour le journaliste, seulement les siens pour un rédacteur', () => {
    const articles = [
      { id: 1, statut: { id: 1, nom: 'brouillon' }, auteurId: 1 },
      { id: 2, statut: { id: 1, nom: 'brouillon' }, auteurId: 2 },
      { id: 3, auteurId: 2 }, // sans statut = brouillon
      { id: 4, statut: { id: 2, nom: 'publie' }, auteurId: 1 }
    ];
    for (const [role, attendu] of [['journaliste', '3'], ['redacteur', '1']]) {
      TestBed.resetTestingModule();
      const fixture = creer([role]);
      TestBed.inject(HttpTestingController).expectOne(`${environment.apiUrl}/articles/admin`).flush(articles);
      fixture.detectChanges();
      const pastille = fixture.nativeElement.querySelector('#adm-menu .adm-pastille') as HTMLElement | null;
      expect(pastille?.textContent?.trim().split(' ')[0]).withContext(role).toBe(attendu);
    }
  });

  it('pas de pastille sans brouillon', () => {
    const fixture = creer(['admin']);
    TestBed.inject(HttpTestingController).expectOne(`${environment.apiUrl}/articles/admin`).flush([]);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.adm-pastille')).toBeNull();
  });

  it('le menu du profil s\'ouvre au clic et se referme avec Échap', () => {
    const fixture = creer(['journaliste']);
    const bouton: HTMLButtonElement = fixture.nativeElement.querySelector('[data-menu="profil"]');

    bouton.click();
    fixture.detectChanges();
    expect(bouton.getAttribute('aria-expanded')).toBe('true');
    expect(fixture.nativeElement.querySelector('.adm-panneau-profil')?.textContent).toContain('Journaliste');

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('.adm-panneau-profil')).toBeNull();
  });

  it("adminGuard : un non-admin est renvoyé à l'accueil du dashboard", () => {
    connecter(['redacteur']);
    TestBed.configureTestingModule({ providers: [provideRouter([]), provideHttpClient()] });
    const resultat = TestBed.runInInjectionContext(() => adminGuard({} as never, {} as never));
    expect(resultat instanceof UrlTree).toBeTrue();
    expect(TestBed.inject(Router).serializeUrl(resultat as UrlTree)).toBe('/dashboard');
  });
});
