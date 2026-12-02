import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

import { Article } from '../../core/models/models';
import { FeaturedArticleComponent } from '../featured-article/featured-article.component';

@Component({
    selector: 'app-recent-articles',
    imports: [FeaturedArticleComponent],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './recent-articles.component.html'
})
export class RecentArticlesComponent {
  @Input({ required: true }) articles: Article[] = [];
}
