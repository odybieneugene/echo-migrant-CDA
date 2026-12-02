import { RouterLink } from '@angular/router';
import { Component, ChangeDetectionStrategy } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';

/** Un lien du pied de page : sans adresse (url null), il s'affiche mais n'est pas cliquable. */
export interface LienExterne {
  nom: string;
  url: string | null;
}

/**
 * Pied de page : réseaux sociaux et boutons de téléchargement de l'application.
 * Les icônes sont dessinées en SVG dans le gabarit (pas de bibliothèque externe : la CSP de nginx la bloquerait).
 * Pour activer un lien plus tard, il suffit de renseigner son `url` ci-dessous.
 */
@Component({
    selector: 'app-footer',
    imports: [NgTemplateOutlet, RouterLink],
    templateUrl: './footer.component.html',
    changeDetection: ChangeDetectionStrategy.Eager,
    styleUrl: './footer.component.scss'
})
export class FooterComponent {
  readonly currentYear = new Date().getFullYear();

  readonly reseaux: LienExterne[] = [
    { nom: 'TikTok', url: null },
    { nom: 'Facebook', url: null },
    { nom: 'Instagram', url: null },
    { nom: 'LinkedIn', url: null },
    { nom: 'X', url: null },
    { nom: 'YouTube', url: null }
  ];

  readonly applis: (LienExterne & { avant: string; magasin: string })[] = [
    { nom: 'App Store', avant: 'Télécharger dans', magasin: "l'App Store", url: null },
    { nom: 'Google Play', avant: 'Disponible sur', magasin: 'Google Play', url: null }
  ];
}
