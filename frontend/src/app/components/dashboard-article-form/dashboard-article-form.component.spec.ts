import { TestBed } from '@angular/core/testing';
import { of } from 'rxjs';
import { ReferenceDataService } from '../../core/services/reference-data.service';
import { DashboardArticleFormComponent } from './dashboard-article-form.component';

const STATUTS = [
  { id: 1, nom: 'brouillon' },
  { id: 2, nom: 'publie' },
  { id: 3, nom: 'archive' }
];

describe('DashboardArticleFormComponent : boutons Enregistrer le brouillon / Publier', () => {
  function creer() {
    TestBed.configureTestingModule({
      imports: [DashboardArticleFormComponent],
      providers: [{
        provide: ReferenceDataService,
        useValue: {
          getCategories: () => of([]), getTypesArticles: () => of([]), getFormats: () => of([]),
          getStatuts: () => of(STATUTS), getTagsSeo: () => of([])
        }
      }]
    });
    const fixture = TestBed.createComponent(DashboardArticleFormComponent);
    fixture.detectChanges();
    const composant = fixture.componentInstance;
    const envois: number[] = [];
    composant.save.subscribe((e) => envois.push(e.data.statutId as number));
    return { fixture, composant, envois };
  }

  function boutons(fixture: { nativeElement: HTMLElement }): string[] {
    return Array.from(fixture.nativeElement.querySelectorAll('button')).map((b) => (b as HTMLElement).textContent!.trim());
  }

  it('nouvel article : « Enregistrer le brouillon » garde le brouillon, « Publier » publie', () => {
    const { fixture, composant, envois } = creer();
    composant.form.controls.titre.setValue('Un titre');
    fixture.detectChanges();
    expect(boutons(fixture)).toContain('Enregistrer le brouillon');
    expect(boutons(fixture)).toContain('Publier');

    composant.submit();
    composant.publier();

    expect(envois).toEqual([1, 2]);
  });

  it('article déjà publié : un seul bouton « Mettre à jour »', () => {
    const { fixture, composant } = creer();
    composant.form.controls.statutId.setValue(2);
    fixture.detectChanges();
    expect(boutons(fixture)).toContain('Mettre à jour');
    expect(boutons(fixture)).not.toContain('Publier');
  });

  it('titre manquant : rien n\'est envoyé', () => {
    const { composant, envois } = creer();
    composant.publier();
    expect(envois).toEqual([]);
  });
});
