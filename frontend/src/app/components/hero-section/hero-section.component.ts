import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

import { RouterLink } from '@angular/router';
import { Article, IMAGE_ARTICLE_PAR_DEFAUT } from '../../core/models/models';

@Component({
    selector: 'app-hero-section',
    imports: [RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './hero-section.component.html'
})
export class HeroSectionComponent {
  readonly imageParDefaut = IMAGE_ARTICLE_PAR_DEFAUT;
  @Input({ required: true }) article!: Article;
}
