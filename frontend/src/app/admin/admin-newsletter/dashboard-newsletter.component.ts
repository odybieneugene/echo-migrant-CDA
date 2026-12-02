import { Component, OnInit, ChangeDetectionStrategy, inject } from '@angular/core';
import { DatePipe } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';
import { InscriptionNewsletter } from '../../core/models/models';
import { NewsletterService } from '../../core/services/newsletter.service';

export const INSCRITS_PAR_PAGE = 20;

/**
 * Onglet "Newsletter" du dashboard (admin) : liste des inscrits, désinscription (ex. demande RGPD).
 * Recherche dans l'email (?q=) et pagination (?page= à partir de 1) faites par l'API.
 */
@Component({
    selector: 'app-dashboard-newsletter',
    imports: [DatePipe, FormsModule],
    changeDetection: ChangeDetectionStrategy.Eager,
    templateUrl: './dashboard-newsletter.component.html',
    styleUrl: './dashboard-newsletter.component.scss'
})
export class DashboardNewsletterComponent implements OnInit {
  private newsletterService = inject(NewsletterService);
  /** Absents dans les tests du composant seul. */
  private route = inject(ActivatedRoute, { optional: true });
  private router = inject(Router, { optional: true });

  inscriptions: InscriptionNewsletter[] = [];
  total = 0;
  nbPages = 1;
  loading = true;
  erreur = '';

  recherche = '';
  saisieRecherche = '';
  page = 1;

  ngOnInit(): void {
    if (!this.route) {
      this.charger();
      return;
    }
    this.route.queryParamMap.subscribe((params) => {
      this.recherche = params.get('q') ?? '';
      this.saisieRecherche = this.recherche;
      const page = Number(params.get('page'));
      this.page = Number.isInteger(page) && page > 0 ? page : 1;
      this.charger();
    });
  }

  charger(): void {
    this.loading = true;
    this.newsletterService.rechercher({ q: this.recherche || null, page: this.page - 1, taille: INSCRITS_PAR_PAGE }).subscribe({
      next: (resultat) => {
        this.inscriptions = resultat.contenu;
        this.total = resultat.totalElements;
        this.nbPages = Math.max(1, resultat.totalPages);
        this.loading = false;
        if (this.page > this.nbPages) {
          this.naviguer({ page: this.nbPages > 1 ? String(this.nbPages) : null });
        }
      },
      error: (err) => {
        this.erreur = err.error?.message ?? 'Impossible de charger les inscriptions.';
        this.loading = false;
      }
    });
  }

  rechercher(): void {
    this.naviguer({ q: this.saisieRecherche.trim() || null, page: null });
  }

  allerPage(page: number): void {
    this.naviguer({ page: page > 1 ? String(page) : null });
  }

  desinscrire(inscription: InscriptionNewsletter): void {
    if (!confirm(`Désinscrire ${inscription.email} de la newsletter ?`)) {
      return;
    }
    this.newsletterService.delete(inscription.id).subscribe({
      next: () => this.charger(),
      error: (err) => (this.erreur = err.error?.message ?? 'La désinscription a échoué.')
    });
  }

  private naviguer(params: Record<string, string | null>): void {
    if (this.router && this.route) {
      this.router.navigate([], { relativeTo: this.route, queryParams: params, queryParamsHandling: 'merge' });
    }
  }
}
