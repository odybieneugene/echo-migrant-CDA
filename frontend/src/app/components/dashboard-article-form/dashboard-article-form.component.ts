import { Component, EventEmitter, Input, OnChanges, OnInit, Output, SimpleChanges, inject, ChangeDetectionStrategy } from '@angular/core';

import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Article, ArticleRequest, NomDescription, TagSeo } from '../../core/models/models';
import { ReferenceDataService } from '../../core/services/reference-data.service';

@Component({
    selector: 'app-dashboard-article-form',
    imports: [ReactiveFormsModule],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './dashboard-article-form.component.html'
})
export class DashboardArticleFormComponent implements OnInit, OnChanges {
  @Input() article: Article | null = null;
  @Output() save = new EventEmitter<{ data: ArticleRequest; image: File | null }>();
  @Output() cancel = new EventEmitter<void>();

  categories: NomDescription[] = [];
  typesArticles: NomDescription[] = [];
  formats: NomDescription[] = [];
  statuts: NomDescription[] = [];
  tagsSeo: TagSeo[] = [];
  imageFile: File | null = null;

  private fb = inject(FormBuilder);

  form = this.fb.group({
    titre: ['', Validators.required],
    resume: [''],
    contenu: [''],
    categorieId: [null as number | null],
    typeArticleId: [null as number | null],
    formatId: [null as number | null],
    statutId: [null as number | null],
    metaTitre: [''],
    metaDescription: [''],
    metaKeywords: [''],
    estEnVedette: [false],
    tagSeoIds: [[] as number[]]
  });

  constructor(private referenceDataService: ReferenceDataService) {}

  ngOnInit(): void {
    this.referenceDataService.getCategories().subscribe((c) => (this.categories = c));
    this.referenceDataService.getTypesArticles().subscribe((t) => (this.typesArticles = t));
    this.referenceDataService.getFormats().subscribe((f) => (this.formats = f));
    this.referenceDataService.getStatuts().subscribe((s) => {
      this.statuts = s;
      // Les statuts arrivent après l'ouverture du formulaire : on présélectionne « brouillon » à ce moment-là.
      if (this.form.controls.statutId.value === null) {
        this.form.controls.statutId.setValue(this.idStatutBrouillon());
      }
    });
    this.referenceDataService.getTagsSeo().subscribe((t) => (this.tagsSeo = t));
    this.patchFromArticle();
  }

  ngOnChanges(changes: SimpleChanges): void {
    if (changes['article']) {
      this.patchFromArticle();
    }
  }

  /** Un article a toujours un statut : « brouillon » par défaut (le backend applique la même règle). */
  private idStatutBrouillon(): number | null {
    return this.statuts.find((s) => s.nom === 'brouillon')?.id ?? null;
  }

  private patchFromArticle(): void {
    if (!this.article) {
      this.form.reset({ estEnVedette: false, tagSeoIds: [], statutId: this.idStatutBrouillon() });
      return;
    }
    this.form.patchValue({
      titre: this.article.titre,
      resume: this.article.resume,
      contenu: this.article.contenu,
      categorieId: this.article.categorie?.id ?? null,
      typeArticleId: this.article.typeArticle?.id ?? null,
      formatId: this.article.format?.id ?? null,
      statutId: this.article.statut?.id ?? this.idStatutBrouillon(),
      metaTitre: this.article.metaTitre,
      metaDescription: this.article.metaDescription,
      metaKeywords: this.article.metaKeywords,
      estEnVedette: this.article.estEnVedette,
      tagSeoIds: this.article.tagsSeo.map((t) => t.id)
    });
  }

  onImageSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.imageFile = input.files?.[0] ?? null;
  }

  toggleTag(tagId: number): void {
    const current = this.form.value.tagSeoIds ?? [];
    const next = current.includes(tagId) ? current.filter((id) => id !== tagId) : [...current, tagId];
    this.form.patchValue({ tagSeoIds: next });
  }

  isTagSelected(tagId: number): boolean {
    return (this.form.value.tagSeoIds ?? []).includes(tagId);
  }

  /** Statut choisi dans la liste (nom), null tant que les statuts ne sont pas chargés. */
  get nomStatutChoisi(): string | null {
    return this.statuts.find((s) => s.id === this.form.controls.statutId.value)?.nom ?? null;
  }

  get estPublie(): boolean {
    return this.nomStatutChoisi === 'publie';
  }

  /** Bouton qui enregistre avec le statut choisi dans la liste. */
  get libelleEnregistrer(): string {
    switch (this.nomStatutChoisi) {
      case 'publie': return 'Mettre à jour';
      case 'brouillon': return 'Enregistrer le brouillon';
      default: return 'Enregistrer';
    }
  }

  /** « Publier » : passe l'article en « publie » quel que soit le statut choisi, puis enregistre. */
  publier(): void {
    const publie = this.statuts.find((s) => s.nom === 'publie');
    if (this.form.invalid || !publie) {
      return;
    }
    this.form.controls.statutId.setValue(publie.id);
    this.submit();
  }

  submit(): void {
    if (this.form.invalid) {
      return;
    }
    this.save.emit({ data: this.form.getRawValue() as ArticleRequest, image: this.imageFile });
  }
}
