import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * Mentions légales (obligatoires pour un site édité en France, loi pour la confiance dans l'économie numérique).
 * Les passages [à compléter] dépendent de l'éditeur et de l'hébergeur réels : à remplir avant la mise en ligne.
 */
@Component({
    selector: 'app-mentions-legales',
    imports: [RouterLink],
    styleUrl: './legal.scss',
    changeDetection: ChangeDetectionStrategy.Eager,
    template: `
    <article class="container py-5 em-legal">
      <h1 class="mb-4">Mentions légales</h1>

      <h2>Éditeur du site</h2>
      <p>
        Echo Migrant<br>
        Responsable de la publication : <mark>[à compléter : nom et prénom]</mark><br>
        Adresse : <mark>[à compléter]</mark><br>
        Contact : <mark>[à compléter : adresse email de contact]</mark><br>
        <mark>[à compléter si besoin : forme juridique, numéro SIREN/RNA]</mark>
      </p>

      <h2>Hébergement</h2>
      <p>
        <mark>[à compléter : nom de l'hébergeur, adresse et téléphone]</mark>
      </p>

      <h2>Propriété intellectuelle</h2>
      <p>
        Les articles, textes et photographies publiés sur Echo Migrant sont protégés par le droit d'auteur.
        Toute reproduction, même partielle, sans l'accord de leurs auteurs est interdite, sauf courte citation
        mentionnant la source.
      </p>

      <h2>Commentaires</h2>
      <p>
        Les commentaires engagent leurs auteurs. La rédaction peut supprimer tout commentaire contraire à la loi
        (propos injurieux, diffamatoires, haineux ou discriminatoires) ou hors sujet. Pour signaler un contenu,
        écrivez à l'adresse de contact ci-dessus.
      </p>

      <h2>Données personnelles</h2>
      <p>
        Le traitement de vos données est décrit dans la
        <a routerLink="/confidentialite">politique de confidentialité</a>.
      </p>
    </article>
  `
})
export class MentionsLegalesComponent {}
