import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

import { RouterLink } from '@angular/router';
import { Article, IMAGE_ARTICLE_PAR_DEFAUT } from '../../core/models/models';

@Component({
    selector: 'app-featured-article',
    imports: [RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './featured-article.component.html'
})
export class FeaturedArticleComponent {
  readonly imageParDefaut = IMAGE_ARTICLE_PAR_DEFAUT;
  @Input({ required: true }) article!: Article;
}
