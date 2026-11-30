import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Utilisateur } from '../models/models';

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

  getAll(): Observable<Utilisateur[]> {
    return this.http.get<Utilisateur[]>(this.baseUrl);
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
