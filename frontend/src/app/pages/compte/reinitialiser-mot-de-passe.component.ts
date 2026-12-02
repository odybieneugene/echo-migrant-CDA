import { Component, inject, ChangeDetectionStrategy } from '@angular/core';
import { AbstractControl, FormBuilder, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';

function identiques(groupe: AbstractControl): ValidationErrors | null {
  const nouveau = groupe.get('nouveauMotDePasse')?.value;
  const confirmation = groupe.get('confirmation')?.value;
  return nouveau && confirmation && nouveau !== confirmation ? { confirmationDifferente: true } : null;
}

/** Choix d'un nouveau mot de passe grâce au lien reçu par email (?jeton=...). */
@Component({
    selector: 'app-reinitialiser-mot-de-passe',
    imports: [ReactiveFormsModule, RouterLink],
    changeDetection: ChangeDetectionStrategy.Eager,
    template: `
    <div class="container py-5" style="max-width: 480px;">
      <h1 class="h3 mb-3">Nouveau mot de passe</h1>
      @if (!jeton) {
        <div class="alert alert-danger" role="alert">Ce lien est incomplet.</div>
        <a routerLink="/mot-de-passe-oublie">Demander un nouveau lien</a>
      } @else if (termine) {
        <div class="alert alert-success" role="status">
          Votre mot de passe a été modifié. Par sécurité, toutes vos sessions ont été fermées.
        </div>
        <a class="btn btn-primary" routerLink="/login">Se connecter</a>
      } @else {
        @if (erreur) {
          <div class="alert alert-danger" role="alert">
            {{ erreur }} <a routerLink="/mot-de-passe-oublie">Demander un nouveau lien</a>
          </div>
        }
        <form [formGroup]="form" (ngSubmit)="enregistrer()" novalidate>
          <div class="mb-3">
            <label class="form-label" for="nouveau-mdp">Nouveau mot de passe</label>
            <input id="nouveau-mdp" type="password" class="form-control" formControlName="nouveauMotDePasse"
                   autocomplete="new-password" aria-describedby="aide-nouveau-mdp"
                   [class.is-invalid]="form.controls.nouveauMotDePasse.touched && form.controls.nouveauMotDePasse.invalid">
            <div id="aide-nouveau-mdp" class="form-text">12 caractères minimum. Une phrase de plusieurs mots est facile à retenir.</div>
            <div class="invalid-feedback">Au moins 12 caractères.</div>
          </div>
          <div class="mb-3">
            <label class="form-label" for="confirmation-mdp">Confirmer le mot de passe</label>
            <input id="confirmation-mdp" type="password" class="form-control" formControlName="confirmation" autocomplete="new-password"
                   [class.is-invalid]="form.controls.confirmation.touched && (form.controls.confirmation.invalid || form.hasError('confirmationDifferente'))">
            <div class="invalid-feedback">Les deux mots de passe ne correspondent pas.</div>
          </div>
          <button type="submit" class="btn btn-primary w-100" [disabled]="envoi">Enregistrer</button>
        </form>
      }
    </div>
  `
})
export class ReinitialiserMotDePasseComponent {
  private authService = inject(AuthService);
  readonly jeton = inject(ActivatedRoute).snapshot.queryParamMap.get('jeton') ?? '';
  readonly form = inject(FormBuilder).nonNullable.group({
    nouveauMotDePasse: ['', [Validators.required, Validators.minLength(12)]],
    confirmation: ['', Validators.required]
  }, { validators: identiques });
  envoi = false;
  termine = false;
  erreur = '';

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.envoi = true;
    this.erreur = '';
    this.authService.reinitialiserMotDePasse(this.jeton, this.form.getRawValue().nouveauMotDePasse).subscribe({
      next: () => {
        this.termine = true;
        this.envoi = false;
      },
      error: (err) => {
        const champs = err.error?.fieldErrors as Record<string, string> | undefined;
        this.erreur = champs ? Object.values(champs).join(' ') : (err.error?.message ?? 'Une erreur est survenue.');
        this.envoi = false;
      }
    });
  }
}
