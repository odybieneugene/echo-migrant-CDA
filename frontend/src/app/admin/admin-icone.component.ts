import { Component, Input, ChangeDetectionStrategy } from '@angular/core';

/** Petites icônes du menu d'administration (SVG en ligne : aucune ressource externe, compatible avec la CSP). */
const ICONES: Record<string, string> = {
  accueil: 'M3 13h8V3H3v10zm0 8h8v-6H3v6zm10 0h8V11h-8v10zm0-18v6h8V3h-8z',
  articles: 'M3 17.25V21h3.75L17.81 9.94l-3.75-3.75L3 17.25zM20.71 7.04a1 1 0 0 0 0-1.41l-2.34-2.34a1 1 0 0 0-1.41 0l-1.83 1.83 3.75 3.75 1.83-1.83z',
  commentaires: 'M20 2H4a2 2 0 0 0-2 2v18l4-4h14a2 2 0 0 0 2-2V4a2 2 0 0 0-2-2z',
  utilisateurs: 'M16 11a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm-8 0a3 3 0 1 0 0-6 3 3 0 0 0 0 6zm0 2c-2.33 0-7 1.17-7 3.5V19h14v-2.5C15 14.17 10.33 13 8 13zm8 0c-.29 0-.62.02-.97.05 1.16.84 1.97 1.97 1.97 3.45V19h6v-2.5c0-2.33-4.67-3.5-7-3.5z',
  newsletter: 'M20 4H4a2 2 0 0 0-2 2v12a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V6a2 2 0 0 0-2-2zm0 4-8 5-8-5V6l8 5 8-5v2z',
  profil: 'M12 12a4 4 0 1 0 0-8 4 4 0 0 0 0 8zm0 2c-2.67 0-8 1.34-8 4v2h16v-2c0-2.66-5.33-4-8-4z',
  site: 'M10 20v-6h4v6h5v-8h3L12 3 2 12h3v8z',
  plus: 'M19 13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z',
  menu: 'M3 18h18v-2H3v2zm0-5h18v-2H3v2zm0-7v2h18V6H3z'
};

@Component({
  selector: 'app-admin-icone',
  standalone: true,
  template: `<svg viewBox="0 0 24 24" [attr.width]="taille" [attr.height]="taille" aria-hidden="true" focusable="false">
    <path [attr.d]="chemin" fill="currentColor"/></svg>`,
  changeDetection: ChangeDetectionStrategy.Eager,
  styles: [':host { display: inline-flex; flex-shrink: 0; }']
})
export class AdminIconeComponent {
  @Input({ required: true }) nom!: string;
  @Input() taille = 20;

  get chemin(): string {
    return ICONES[this.nom] ?? '';
  }
}
