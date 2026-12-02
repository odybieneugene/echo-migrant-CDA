import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

import { RouterLink } from '@angular/router';
import { Article, IMAGE_ARTICLE_PAR_DEFAUT } from '../../core/models/models';

@Component({
    selector: 'app-featured-videos',
    imports: [RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './featured-videos.component.html'
})
export class FeaturedVideosComponent {
  @Input() videos: Article[] = [];
  readonly imageParDefaut = IMAGE_ARTICLE_PAR_DEFAUT;
}
