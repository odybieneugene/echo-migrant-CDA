import { Component, inject, ChangeDetectionStrategy } from '@angular/core';
import { NavigationEnd, Router, RouterOutlet } from '@angular/router';
import { toSignal } from '@angular/core/rxjs-interop';
import { filter, map } from 'rxjs';
import { NavbarComponent } from './components/navbar/navbar.component';
import { FooterComponent } from './components/footer/footer.component';

@Component({
    selector: 'app-root',
    imports: [RouterOutlet, NavbarComponent, FooterComponent],
    templateUrl: './app.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    styleUrl: './app.component.scss'
})
export class AppComponent {
  title = 'Echo Migrant';
  private router = inject(Router);

  /** Vrai dans l'administration (/dashboard...) : elle a sa propre barre et son propre menu. */
  readonly espaceAdmin = toSignal(
    this.router.events.pipe(
      filter((e): e is NavigationEnd => e instanceof NavigationEnd),
      map((e) => AppComponent.estAdmin(e.urlAfterRedirects))
    ),
    { initialValue: AppComponent.estAdmin(this.router.url) }
  );

  static estAdmin(url: string): boolean {
    return /^\/dashboard(\/|\?|#|$)/.test(url);
  }
}
