import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { PageResponse, Utilisateur } from '../models/models';

export interface NouvelUtilisateur {
  prenom: string;
  nom: string;
  email: string;
  role: string;
  password: string;
}

/** Administration des comptes (routes réservées à l'admin côté API). */
@Injectable({ providedIn: 'root' })
export class UtilisateurService {
  private readonly baseUrl = `${environment.apiUrl}/utilisateurs`;

  constructor(private http: HttpClient) {}

  /** Comptes page par page (`page` à partir de 0), recherche dans le nom et l'email, filtre par rôle. */
  rechercher(criteres: { q?: string | null; role?: string | null; page: number; taille: number }): Observable<PageResponse<Utilisateur>> {
    const params: Record<string, string> = { page: String(criteres.page), taille: String(criteres.taille) };
    if (criteres.q) {
      params['q'] = criteres.q;
    }
    if (criteres.role) {
      params['role'] = criteres.role;
    }
    return this.http.get<PageResponse<Utilisateur>>(this.baseUrl, { params });
  }

  /** Crée le compte d'une personne (elle n'a pas à s'inscrire) ; elle changera son mot de passe dans "Mon compte". */
  create(payload: NouvelUtilisateur): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(this.baseUrl, payload);
  }

  updateRoles(id: number, roles: string[]): Observable<Utilisateur> {
    return this.http.put<Utilisateur>(`${this.baseUrl}/${id}/roles`, { roles });
  }

  /** Ma photo de profil (page "Mon compte"). */
  changerMaPhoto(photo: File): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(`${environment.apiUrl}/compte/photo`, this.formulaire(photo));
  }

  retirerMaPhoto(): Observable<Utilisateur> {
    return this.http.delete<Utilisateur>(`${environment.apiUrl}/compte/photo`);
  }

  /** Photo de quelqu'un d'autre (admin). */
  changerPhoto(id: number, photo: File): Observable<Utilisateur> {
    return this.http.post<Utilisateur>(`${this.baseUrl}/${id}/photo`, this.formulaire(photo));
  }

  retirerPhoto(id: number): Observable<Utilisateur> {
    return this.http.delete<Utilisateur>(`${this.baseUrl}/${id}/photo`);
  }

  private formulaire(photo: File): FormData {
    const donnees = new FormData();
    donnees.append('photo', photo);
    return donnees;
  }

  delete(id: number): Observable<void> {
    return this.http.delete<void>(`${this.baseUrl}/${id}`);
  }
}
