import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { AuthService } from '../../core/services/auth.service';
import { NewsletterService } from '../../core/services/newsletter.service';

/** Ce que fait la page, selon la route (voir app.routes.ts, `data.action`). */
export type ActionLien = 'verifier-email' | 'desinscription-newsletter';

const TEXTES: Record<ActionLien, { titre: string; bouton: string; explication: string }> = {
  'verifier-email': {
    titre: 'Confirmation de votre adresse email',
    bouton: 'Confirmer mon adresse',
    explication: 'Confirmez votre adresse pour pouvoir commenter les articles.'
  },
  'desinscription-newsletter': {
    titre: 'Désinscription de la newsletter',
    bouton: 'Me désinscrire',
    explication: 'Vous ne recevrez plus la newsletter d\'Echo Migrant.'
  }
};

/**
 * Pages ouvertes depuis un lien reçu par email (?jeton=...). L'action demande un clic : certains
 * logiciels de messagerie ouvrent les liens pour les analyser, ils ne doivent pas déclencher l'action.
 */
@Component({
    selector: 'app-lien-email',
    imports: [RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    template: `
    <div class="container py-5" style="max-width: 520px;">
      <h1 class="h3 mb-3">{{ textes.titre }}</h1>
      @if (!jeton) {
        <div class="alert alert-danger" role="alert">Ce lien est incomplet. Copiez-le en entier depuis l'email.</div>
      } @else if (message) {
        <div class="alert alert-success" role="status">{{ message }}</div>
        <a routerLink="/">Retour à l'accueil</a>
      } @else {
        <p>{{ textes.explication }}</p>
        @if (erreur) {
          <div class="alert alert-danger" role="alert">{{ erreur }}</div>
        }
        <button type="button" class="btn btn-primary" [disabled]="envoi" (click)="valider()">{{ textes.bouton }}</button>
      }
    </div>
  `
})
export class LienEmailComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private authService = inject(AuthService);
  private newsletterService = inject(NewsletterService);

  action: ActionLien = 'verifier-email';
  jeton = '';
  envoi = false;
  message = '';
  erreur = '';

  get textes() {
    return TEXTES[this.action];
  }

  ngOnInit(): void {
    this.action = this.route.snapshot.data['action'] ?? 'verifier-email';
    this.jeton = this.route.snapshot.queryParamMap.get('jeton') ?? '';
  }

  valider(): void {
    this.envoi = true;
    this.erreur = '';
    const requete: Observable<{ message: string }> = this.action === 'verifier-email'
      ? this.authService.verifierEmail(this.jeton)
      : this.newsletterService.desinscrire(this.jeton);
    requete.subscribe({
      next: (res) => {
        this.message = res.message;
        this.envoi = false;
      },
      error: (err) => {
        this.erreur = err.error?.message ?? 'Une erreur est survenue. Réessayez.';
        this.envoi = false;
      }
    });
  }
}
