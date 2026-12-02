import { Component, ChangeDetectionStrategy } from '@angular/core';
import { RouterLink } from '@angular/router';

/**
 * Politique de confidentialité (RGPD). Elle décrit ce que fait réellement l'application :
 * si une donnée collectée change, mettre cette page à jour.
 * Les passages [à compléter] dépendent de l'éditeur et de l'hébergeur réels.
 */
@Component({
    selector: 'app-confidentialite',
    imports: [RouterLink],
    styleUrl: './legal.scss',
    changeDetection: ChangeDetectionStrategy.Eager,
    template: `
    <article class="container py-5 em-legal">
      <h1 class="mb-4">Politique de confidentialité</h1>

      <h2>Responsable du traitement</h2>
      <p>
        <mark>[à compléter : nom de l'éditeur]</mark>, joignable à <mark>[à compléter : adresse email de contact]</mark>.
      </p>

      <h2>Données collectées et pourquoi</h2>
      <ul>
        <li>
          <strong>Compte</strong> : nom, prénom, adresse email, mot de passe (enregistré sous forme hachée, irréversible : personne ne peut le lire),
          photo de profil si vous en ajoutez une. Ils servent à vous connecter et à signer vos commentaires
          (base légale : exécution du service que vous demandez).
        </li>
        <li>
          <strong>Commentaires</strong> : le texte, la date, et l'article concerné. Votre nom et votre photo
          s'affichent à côté du commentaire.
        </li>
        <li>
          <strong>Newsletter</strong> : votre adresse email seulement (base légale : votre consentement).
          Chaque email contient un lien de désinscription.
        </li>
        <li>
          <strong>Sécurité</strong> : l'adresse IP est utilisée, en mémoire seulement, pour limiter les tentatives
          de connexion et les envois abusifs ; elle n'est pas enregistrée en base.
        </li>
      </ul>

      <h2>Cookies</h2>
      <p>
        Le site n'utilise <strong>aucun cookie publicitaire ni de mesure d'audience</strong>. Deux cookies
        techniques, indispensables, maintiennent votre connexion (session de 7 jours au plus) ; ils sont effacés
        à la déconnexion. Ils ne demandent pas de consentement.
      </p>

      <h2>Durée de conservation</h2>
      <ul>
        <li>Compte et commentaires : tant que le compte existe.</li>
        <li>Newsletter : jusqu'à la désinscription.</li>
        <li>Liens envoyés par email (confirmation, nouveau mot de passe) : 48 heures au plus.</li>
      </ul>

      <h2>Destinataires</h2>
      <p>
        Vos données ne sont ni vendues ni cédées. Elles sont stockées chez notre hébergeur
        (<mark>[à compléter : nom et pays de l'hébergeur]</mark>) et les emails passent par notre prestataire d'envoi
        (<mark>[à compléter : nom du service SMTP]</mark>).
      </p>

      <h2>Vos droits</h2>
      <p>
        Vous pouvez à tout moment consulter et modifier vos informations, et <strong>supprimer votre compte</strong>
        depuis la page <a routerLink="/mon-compte">Mon compte</a> : vos commentaires sont alors supprimés.
        Pour toute autre demande (accès, rectification, opposition, portabilité), écrivez à l'adresse de contact.
        Vous pouvez aussi saisir la CNIL (<a href="https://www.cnil.fr" target="_blank" rel="noopener noreferrer">cnil.fr</a>).
      </p>
    </article>
  `
})
export class ConfidentialiteComponent {}
