import { Component, inject, ChangeDetectionStrategy } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

/** « Mot de passe oublié » : envoie un lien de réinitialisation, valable une heure. */
@Component({
    selector: 'app-mot-de-passe-oublie',
    imports: [ReactiveFormsModule, RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    template: `
    <div class="container py-5" style="max-width: 480px;">
      <h1 class="h3 mb-3">Mot de passe oublié</h1>
      @if (message) {
        <div class="alert alert-success" role="status">{{ message }}</div>
        <p class="small text-muted">Pensez à regarder dans les courriers indésirables. Le lien est valable une heure.</p>
        <a routerLink="/login">Retour à la connexion</a>
      } @else {
        <p>Indiquez l'adresse email de votre compte : nous vous enverrons un lien pour choisir un nouveau mot de passe.</p>
        @if (erreur) {
          <div class="alert alert-danger" role="alert">{{ erreur }}</div>
        }
        <form [formGroup]="form" (ngSubmit)="envoyer()" novalidate>
          <div class="mb-3">
            <label class="form-label" for="email-oubli">Email</label>
            <input id="email-oubli" type="email" class="form-control" formControlName="email" autocomplete="email"
                   [class.is-invalid]="form.controls.email.touched && form.controls.email.invalid">
            <div class="invalid-feedback">Saisissez une adresse email valide.</div>
          </div>
          <button type="submit" class="btn btn-primary w-100" [disabled]="envoi">Envoyer le lien</button>
        </form>
        <p class="mt-3 mb-0"><a routerLink="/login">Retour à la connexion</a></p>
      }
    </div>
  `
})
export class MotDePasseOublieComponent {
  private authService = inject(AuthService);
  readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]]
  });
  envoi = false;
  message = '';
  erreur = '';

  envoyer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.envoi = true;
    this.erreur = '';
    this.authService.motDePasseOublie(this.form.getRawValue().email.trim()).subscribe({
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
