import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Commentaire, PageResponse } from '../models/models';

@Injectable({ providedIn: 'root' })
export class CommentaireService {
  private readonly baseUrl = `${environment.apiUrl}/commentaires`;

  constructor(private http: HttpClient) {}

  getByArticle(articleId: number): Observable<Commentaire[]> {
    return this.http.get<Commentaire[]>(this.baseUrl, { params: { articleId: String(articleId) } });
  }

  /** Tous les commentaires du site, paginés, du plus récent au plus ancien (admin uniquement). */
  pageAdmin(criteres: { q?: string | null; page: number; taille: number }): Observable<PageResponse<Commentaire>> {
    const params: Record<string, string> = { page: String(criteres.page), taille: String(criteres.taille) };
    if (criteres.q) {
      params['q'] = criteres.q;
    }
    return this.http.get<PageResponse<Commentaire>>(this.baseUrl, { params });
  }

  create(articleId: number, contenu: string): Observable<Commentaire> {
    return this.http.post<Commentaire>(this.baseUrl, { articleId, contenu });
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
