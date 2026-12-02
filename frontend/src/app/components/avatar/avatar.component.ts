import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

/**
 * Couleurs de fond des avatars à initiales : toutes assez foncées pour un texte blanc lisible
 * (contraste supérieur à 4.5:1).
 */
export const COULEURS_AVATAR = ['#1F3A5F', '#7A2E5C', '#2E6B3A', '#8A4B12', '#4B3B8F', '#0F5E6B', '#9C2F2F', '#3D4A5C'];

/** Deux initiales : prénom + nom ("Camille Martin" -> "CM"), "?" si rien n'est connu. */
export function initiales(prenom?: string | null, nom?: string | null): string {
  const lettre = (texte?: string | null) => (texte ?? '').trim().charAt(0).toLocaleUpperCase('fr-FR');
  return (lettre(prenom) + lettre(nom)) || '?';
}

/** Toujours la même couleur pour une même personne, différente d'une personne à l'autre. */
export function couleurAvatar(cle: string): string {
  let somme = 0;
  for (const caractere of cle) {
    somme = (somme * 31 + caractere.charCodeAt(0)) >>> 0;
  }
  return COULEURS_AVATAR[somme % COULEURS_AVATAR.length];
}

/**
 * Photo de profil ronde, ou avatar avec les initiales si la personne n'a pas de photo
 * (ou si l'image ne se charge pas). Décoratif : le nom est toujours écrit à côté.
 */
@Component({
  selector: 'app-avatar',
  standalone: true,
  template: `
    @if (photoUrl && !photoEnErreur) {
      <img class="em-avatar" [src]="photoUrl" alt="" aria-hidden="true"
           [style.width.px]="taille" [style.height.px]="taille" (error)="photoEnErreur = true">
    } @else {
      <span class="em-avatar em-avatar-initiales" aria-hidden="true"
            [style.width.px]="taille" [style.height.px]="taille" [style.font-size.px]="taille * 0.4"
            [style.background-color]="couleur">{{ lettres }}</span>
    }
  `,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [`
    :host { display: inline-flex; flex-shrink: 0; }
    .em-avatar { border-radius: 50%; object-fit: cover; display: inline-flex; }
    .em-avatar-initiales {
      align-items: center; justify-content: center;
      color: #fff; font-weight: 600; line-height: 1; letter-spacing: 0.02em; user-select: none;
    }
  `]
})
export class AvatarComponent {
  @Input() prenom?: string | null;
  @Input() nom?: string | null;
  @Input() set photoUrl(url: string | null | undefined) {
    this._photoUrl = url ?? null;
    this.photoEnErreur = false; // nouvelle photo : on réessaie de l'afficher
  }
  get photoUrl(): string | null {
    return this._photoUrl;
  }
  /** Diamètre en pixels. */
  @Input() taille = 32;

  photoEnErreur = false;
  private _photoUrl: string | null = null;

  get lettres(): string {
    return initiales(this.prenom, this.nom);
  }

  get couleur(): string {
    return couleurAvatar(`${this.prenom ?? ''} ${this.nom ?? ''}`);
  }
}
