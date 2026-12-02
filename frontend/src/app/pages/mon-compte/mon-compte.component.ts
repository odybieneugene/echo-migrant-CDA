import { Component, inject, ChangeDetectionStrategy } from '@angular/core';

import { Utilisateur } from '../../core/models/models';
import { AbstractControl, FormBuilder, FormsModule, ReactiveFormsModule, ValidationErrors, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/services/auth.service';
import { UtilisateurService } from '../../core/services/utilisateur.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';
import { verifierPhoto } from '../../components/avatar/verifier-photo';

/** Les deux saisies du nouveau mot de passe doivent être identiques. */
function confirmationIdentique(group: AbstractControl): ValidationErrors | null {
  const nouveau = group.get('nouveauMotDePasse')?.value;
  const confirmation = group.get('confirmation')?.value;
  return nouveau && confirmation && nouveau !== confirmation ? { confirmationDifferente: true } : null;
}

@Component({
    selector: 'app-mon-compte',
    imports: [FormsModule, ReactiveFormsModule, AvatarComponent],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './mon-compte.component.html'
})
export class MonCompteComponent {
  readonly authService = inject(AuthService);
  private fb = inject(FormBuilder);
  private utilisateurService = inject(UtilisateurService);
  private router = inject(Router);

  /** Rappel de confirmation de l'adresse email. */
  renvoiEnCours = false;
  messageRenvoi = '';

  /** Suppression du compte (mot de passe redemandé). */
  motDePasseSuppression = '';
  suppressionEnCours = false;
  erreurSuppression = '';

  /** Photo de profil : envoi en cours, et message de résultat. */
  photoEnCours = false;
  messagePhoto: { type: 'success' | 'danger'; texte: string } | null = null;

  readonly libellesRoles: Record<string, string> = {
    admin: 'Administrateur', journaliste: 'Journaliste', redacteur: 'Rédacteur', lecteur: 'Lecteur'
  };

  form = this.fb.nonNullable.group({
    motDePasseActuel: ['', Validators.required],
    nouveauMotDePasse: ['', [Validators.required, Validators.minLength(12)]],
    confirmation: ['', Validators.required]
  }, { validators: confirmationIdentique });

  loading = false;
  succes = false;
  erreur = '';

  choisirPhoto(evenement: Event): void {
    const champ = evenement.target as HTMLInputElement;
    const photo = champ.files?.[0];
    champ.value = ''; // permet de rechoisir le même fichier
    if (!photo) {
      return;
    }
    const probleme = verifierPhoto(photo);
    if (probleme) {
      this.messagePhoto = { type: 'danger', texte: probleme };
      return;
    }
    this.photoEnCours = true;
    this.utilisateurService.changerMaPhoto(photo).subscribe({
      next: (user) => this.photoEnregistree(user, 'Votre photo de profil a été mise à jour.'),
      error: (err) => this.photoEnErreur(err)
    });
  }

  retirerPhoto(): void {
    this.photoEnCours = true;
    this.utilisateurService.retirerMaPhoto().subscribe({
      next: (user) => this.photoEnregistree(user, 'Votre photo a été retirée : vos initiales s\'affichent à la place.'),
      error: (err) => this.photoEnErreur(err)
    });
  }

  private photoEnregistree(user: Utilisateur, texte: string): void {
    this.authService.mettreAJourUtilisateur(user);
    this.photoEnCours = false;
    this.messagePhoto = { type: 'success', texte };
  }

  private photoEnErreur(err: { error?: { message?: string } }): void {
    this.photoEnCours = false;
    this.messagePhoto = { type: 'danger', texte: err.error?.message ?? 'Une erreur est survenue.' };
  }

  renvoyerLien(): void {
    this.renvoiEnCours = true;
    this.authService.renvoyerVerification().subscribe({
      next: (res) => {
        this.messageRenvoi = res.message;
        this.renvoiEnCours = false;
      },
      error: (err) => {
        this.messageRenvoi = err.error?.message ?? 'Envoi impossible pour le moment.';
        this.renvoiEnCours = false;
      }
    });
  }

  supprimerCompte(): void {
    if (!this.motDePasseSuppression || !confirm('Supprimer définitivement votre compte ? Cette action ne peut pas être annulée.')) {
      return;
    }
    this.suppressionEnCours = true;
    this.erreurSuppression = '';
    this.authService.supprimerMonCompte(this.motDePasseSuppression).subscribe({
      next: () => this.router.navigate(['/'], { state: { message: 'Votre compte a été supprimé.' } }),
      error: (err) => {
        this.erreurSuppression = err.error?.message ?? 'La suppression a échoué.';
        this.suppressionEnCours = false;
      }
    });
  }

  enregistrer(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.loading = true;
    this.succes = false;
    this.erreur = '';
    const { motDePasseActuel, nouveauMotDePasse } = this.form.getRawValue();
    this.authService.changerMotDePasse(motDePasseActuel, nouveauMotDePasse).subscribe({
      next: () => {
        this.succes = true;
        this.loading = false;
        this.form.reset();
      },
      error: (err) => {
        const champs = err.error?.fieldErrors;
        this.erreur = champs ? Object.values(champs).join(' ') : (err.error?.message ?? 'Une erreur est survenue.');
        this.loading = false;
      }
    });
  }
}
