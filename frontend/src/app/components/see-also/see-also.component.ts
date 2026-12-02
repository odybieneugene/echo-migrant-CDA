import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

import { RouterLink } from '@angular/router';
import { Article } from '../../core/models/models';

@Component({
    selector: 'app-see-also',
    imports: [RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './see-also.component.html'
})
export class SeeAlsoComponent {
  @Input() articles: Article[] = [];
}
