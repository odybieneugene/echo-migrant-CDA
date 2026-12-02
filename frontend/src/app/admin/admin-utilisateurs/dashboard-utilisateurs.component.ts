import { Component, OnInit, inject, ChangeDetectionStrategy } from '@angular/core';

import { HttpErrorResponse } from '@angular/common/http';
import { AbstractControl, FormBuilder, FormsModule, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { Utilisateur } from '../../core/models/models';
import { UtilisateurService } from '../../core/services/utilisateur.service';
import { AuthService } from '../../core/services/auth.service';
import { AvatarComponent } from '../../components/avatar/avatar.component';
import { verifierPhoto } from '../../components/avatar/verifier-photo';

/** Rôles fixes posés par les migrations, du plus élevé au plus simple. */
export const ROLES = [
  { nom: 'admin', libelle: 'Administrateur' },
  { nom: 'journaliste', libelle: 'Journaliste' },
  { nom: 'redacteur', libelle: 'Rédacteur' },
  { nom: 'lecteur', libelle: 'Lecteur' }
];

export const UTILISATEURS_PAR_PAGE = 20;

/**
 * Onglet "Utilisateurs" du dashboard (admin) : créer le compte de quelqu'un (sans qu'il ait à s'inscrire),
 * attribuer un rôle, supprimer un compte.
 * Un compte = un rôle dans cette interface (l'API accepte plusieurs rôles).
 * Recherche (?q=), filtre par rôle (?role=) et pagination (?page= à partir de 1) faits par l'API.
 */
@Component({
    selector: 'app-dashboard-utilisateurs',
    imports: [FormsModule, ReactiveFormsModule, AvatarComponent],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './dashboard-utilisateurs.component.html',
    styleUrl: './dashboard-utilisateurs.component.scss'
})
export class DashboardUtilisateursComponent implements OnInit {
  readonly roles = ROLES;
  /** Comptes de la page affichée. */
  utilisateurs: Utilisateur[] = [];
  total = 0;
  nbPages = 1;
  loading = true;

  // Filtres (lus dans l'adresse)
  recherche = '';
  saisieRecherche = '';
  filtreRole = '';
  page = 1;
  message: { type: 'success' | 'danger'; texte: string } | null = null;

  /** Formulaire "Ajouter une personne" (masqué tant qu'on ne clique pas sur le bouton). */
  formulaireOuvert = false;
  enregistrement = false;
  private fb = inject(FormBuilder);
  /** Absents dans les tests du composant seul. */
  private route = inject(ActivatedRoute, { optional: true });
  private router = inject(Router, { optional: true });
  readonly nouveauCompte = this.fb.nonNullable.group({
    prenom: ['', Validators.required],
    nom: ['', Validators.required],
    // Email vérifié sans ses espaces : un email copié-collé avec un espace final reste accepté (il est nettoyé à l'envoi)
    email: ['', [Validators.required, (c: AbstractControl) => Validators.email({ value: String(c.value ?? '').trim() } as AbstractControl)]],
    role: ['redacteur', Validators.required],
    password: ['', [Validators.required, Validators.minLength(12)]]
  });

  constructor(private utilisateurService: UtilisateurService, private authService: AuthService) {}

  ngOnInit(): void {
    if (!this.route) {
      this.charger();
      return;
    }
    this.route.queryParamMap.subscribe((params) => {
      // « + Créer > Utilisateur » ou « Utilisateurs > Ajouter » : formulaire ouvert d'emblée
      if (params.get('ajouter')) {
        this.ouvrirFormulaire();
      } else {
        this.formulaireOuvert = false;
      }
      this.recherche = params.get('q') ?? '';
      this.saisieRecherche = this.recherche;
      const role = params.get('role') ?? '';
      this.filtreRole = ROLES.some((r) => r.nom === role) ? role : '';
      const page = Number(params.get('page'));
      this.page = Number.isInteger(page) && page > 0 ? page : 1;
      this.charger();
    });
  }

  charger(): void {
    this.loading = true;
    this.utilisateurService.rechercher({
      q: this.recherche || null, role: this.filtreRole || null, page: this.page - 1, taille: UTILISATEURS_PAR_PAGE
    }).subscribe({
      next: (resultat) => {
        this.utilisateurs = resultat.contenu;
        this.total = resultat.totalElements;
        this.nbPages = Math.max(1, resultat.totalPages);
        this.loading = false;
        // Page au-delà de la dernière (après une suppression) : on revient à la dernière page existante
        if (this.page > this.nbPages) {
          this.naviguer({ page: this.nbPages > 1 ? String(this.nbPages) : null });
        }
      },
      error: (err) => {
        this.afficherErreur(err);
        this.loading = false;
      }
    });
  }

  rechercher(): void {
    this.naviguer({ q: this.saisieRecherche.trim() || null, role: this.filtreRole || null, page: null });
  }

  allerPage(page: number): void {
    this.naviguer({ page: page > 1 ? String(page) : null });
  }

  private naviguer(params: Record<string, string | null>): void {
    if (this.router && this.route) {
      this.router.navigate([], { relativeTo: this.route, queryParams: params, queryParamsHandling: 'merge' });
    }
  }

  /** Rôle principal affiché : le plus élevé que possède l'utilisateur. */
  rolePrincipal(utilisateur: Utilisateur): string {
    return ROLES.find((r) => utilisateur.roles.includes(r.nom))?.nom ?? 'lecteur';
  }

  estMoi(utilisateur: Utilisateur): boolean {
    return utilisateur.id === this.authService.currentUser()?.id;
  }

  changerRole(utilisateur: Utilisateur, nouveauRole: string): void {
    this.utilisateurService.updateRoles(utilisateur.id, [nouveauRole]).subscribe({
      next: (maj) => {
        utilisateur.roles = maj.roles;
        const libelle = ROLES.find((r) => r.nom === nouveauRole)?.libelle ?? nouveauRole;
        this.message = { type: 'success', texte: `${utilisateur.prenom} ${utilisateur.nom} est maintenant : ${libelle}.` };
      },
      error: (err) => {
        this.afficherErreur(err);
        this.charger(); // remet la liste déroulante sur la valeur réelle
      }
    });
  }

  ouvrirFormulaire(): void {
    this.nouveauCompte.reset();
    this.formulaireOuvert = true;
    this.message = null;
  }

  creerCompte(): void {
    if (this.nouveauCompte.invalid) {
      this.nouveauCompte.markAllAsTouched();
      return;
    }
    const valeurs = this.nouveauCompte.getRawValue();
    const payload = { ...valeurs, prenom: valeurs.prenom.trim(), nom: valeurs.nom.trim(), email: valeurs.email.trim() };
    this.enregistrement = true;
    this.utilisateurService.create(payload).subscribe({
      next: (cree) => {
        this.enregistrement = false;
        this.formulaireOuvert = false;
        this.charger(); // le nouveau compte apparaît à sa place (ordre de création), compteur à jour
        const libelle = ROLES.find((r) => r.nom === payload.role)?.libelle ?? payload.role;
        this.message = {
          type: 'success',
          texte: `Compte de ${cree.prenom} ${cree.nom} créé (${libelle}). Transmettez-lui son email et son mot de passe : `
            + 'il pourra le changer dans « Mon compte ».'
        };
      },
      error: (err) => {
        this.enregistrement = false;
        this.afficherErreur(err);
      }
    });
  }

  /** L'admin change la photo de quelqu'un. */
  choisirPhoto(utilisateur: Utilisateur, evenement: Event): void {
    const champ = evenement.target as HTMLInputElement;
    const photo = champ.files?.[0];
    champ.value = '';
    if (!photo) {
      return;
    }
    const probleme = verifierPhoto(photo);
    if (probleme) {
      this.message = { type: 'danger', texte: probleme };
      return;
    }
    this.utilisateurService.changerPhoto(utilisateur.id, photo).subscribe({
      next: (maj) => this.photoModifiee(utilisateur, maj, `Photo de ${utilisateur.prenom} ${utilisateur.nom} mise à jour.`),
      error: (err) => this.afficherErreur(err)
    });
  }

  /** L'admin retire la photo de quelqu'un (ex. photo inappropriée). */
  retirerPhoto(utilisateur: Utilisateur): void {
    this.utilisateurService.retirerPhoto(utilisateur.id).subscribe({
      next: (maj) => this.photoModifiee(utilisateur, maj, `Photo de ${utilisateur.prenom} ${utilisateur.nom} retirée.`),
      error: (err) => this.afficherErreur(err)
    });
  }

  private photoModifiee(utilisateur: Utilisateur, maj: Utilisateur, texte: string): void {
    utilisateur.photoUrl = maj.photoUrl;
    if (this.estMoi(utilisateur)) {
      this.authService.mettreAJourUtilisateur(maj); // l'avatar du menu suit
    }
    this.message = { type: 'success', texte };
  }

  supprimer(utilisateur: Utilisateur): void {
    if (!confirm(`Supprimer définitivement le compte de ${utilisateur.prenom} ${utilisateur.nom} (${utilisateur.email}) ?`)) {
      return;
    }
    this.utilisateurService.delete(utilisateur.id).subscribe({
      next: () => {
        this.charger();
        this.message = { type: 'success', texte: `Compte de ${utilisateur.prenom} ${utilisateur.nom} supprimé.` };
      },
      error: (err) => this.afficherErreur(err)
    });
  }

  private afficherErreur(err: HttpErrorResponse): void {
    this.message = { type: 'danger', texte: err.error?.message ?? 'Une erreur est survenue.' };
  }
}
