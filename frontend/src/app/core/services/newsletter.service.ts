import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { InscriptionNewsletter, PageResponse } from '../models/models';

@Injectable({ providedIn: 'root' })
export class NewsletterService {
  private readonly baseUrl = `${environment.apiUrl}/newsletter`;

  constructor(private http: HttpClient) {}

  /** Public. Même réponse que l'email soit nouveau ou déjà inscrit. */
  inscrire(email: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(this.baseUrl, { email });
  }

  /** Public : lien de désinscription reçu par email. */
  desinscrire(jeton: string): Observable<{ message: string }> {
    return this.http.post<{ message: string }>(`${this.baseUrl}/desinscription`, { jeton });
  }

  /** Admin uniquement : inscrits page par page (`page` à partir de 0), du plus récent au plus ancien. */
  rechercher(criteres: { q?: string | null; page: number; taille: number }): Observable<PageResponse<InscriptionNewsletter>> {
    const params: Record<string, string> = { page: String(criteres.page), taille: String(criteres.taille) };
    if (criteres.q) {
      params['q'] = criteres.q;
    }
    return this.http.get<PageResponse<InscriptionNewsletter>>(this.baseUrl, { params });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
