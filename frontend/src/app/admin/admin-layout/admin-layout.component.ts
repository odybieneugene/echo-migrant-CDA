import { Component, ElementRef, HostListener, inject, ChangeDetectionStrategy } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { AuthService } from '../../core/services/auth.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';
import { AdminIconeComponent } from '../admin-icone.component';
import { CompteursAdminService } from '../compteurs-admin.service';

const LIBELLES_ROLES: Record<string, string> = {
  admin: 'Administrateur', journaliste: 'Journaliste', redacteur: 'Rédacteur', lecteur: 'Lecteur'
};

/**
 * Espace d'administration, sur le modèle du tableau de bord de WordPress :
 * barre sombre en haut (site, « + Créer », « Bonjour, Prénom » et menu du profil),
 * menu vertical à gauche (replié derrière un bouton sur téléphone), page courante à droite.
 * Le menu et le pied de page du site public sont masqués ici (voir AppComponent).
 */
@Component({
    selector: 'app-admin-layout',
    imports: [RouterOutlet, RouterLink, RouterLinkActive, AvatarComponent, AdminIconeComponent],
    templateUrl: './admin-layout.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    styleUrl: './admin-layout.component.scss'
})
export class AdminLayoutComponent {
  readonly authService = inject(AuthService);
  private router = inject(Router);
  private element = inject(ElementRef<HTMLElement>);
  readonly compteurs = inject(CompteursAdminService);

  /** Menu déroulant ouvert dans la barre du haut. */
  deroulant: 'creer' | 'profil' | null = null;
  /** Menu latéral ouvert (téléphone uniquement : il est toujours visible sur grand écran). */
  menuOuvert = false;

  constructor() {
    this.compteurs.charger();
    // Changer de page referme les menus
    this.router.events.pipe(filter((e) => e instanceof NavigationEnd), takeUntilDestroyed()).subscribe(() => {
      this.deroulant = null;
      this.menuOuvert = false;
    });
  }

  get estAdmin(): boolean {
    return this.authService.hasRole('admin');
  }

  get libelleRole(): string {
    const roles = this.authService.currentUser()?.roles ?? [];
    const principal = ['admin', 'journaliste', 'redacteur', 'lecteur'].find((r) => roles.includes(r));
    return principal ? LIBELLES_ROLES[principal] : '';
  }

  /** Vrai si la page courante appartient à cette rubrique (pour déplier son sous-menu). */
  dansRubrique(chemin: string): boolean {
    return this.router.url.split('?')[0].startsWith(chemin);
  }

  basculer(menu: 'creer' | 'profil'): void {
    this.deroulant = this.deroulant === menu ? null : menu;
  }

  deconnexion(): void {
    this.authService.logout();
    this.router.navigate(['/']);
  }

  /** Un clic ailleurs que dans un menu déroulant le referme. */
  @HostListener('document:click', ['$event'])
  clicAilleurs(evenement: MouseEvent): void {
    const cible = evenement.target as HTMLElement | null;
    if (this.deroulant && !cible?.closest('.adm-deroulant')) {
      this.deroulant = null;
    }
  }

  /** Échap referme les menus et rend le focus au bouton qui les ouvre. */
  @HostListener('document:keydown.escape')
  echap(): void {
    if (this.deroulant) {
      const bouton = this.element.nativeElement.querySelector(`[data-menu="${this.deroulant}"]`) as HTMLElement | null;
      this.deroulant = null;
      bouton?.focus();
    }
    this.menuOuvert = false;
  }
}
