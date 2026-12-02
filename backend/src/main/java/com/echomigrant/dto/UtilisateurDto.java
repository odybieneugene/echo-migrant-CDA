package com.echomigrant.dto;

import com.echomigrant.entity.Role;
import com.echomigrant.entity.Utilisateur;

import java.util.Set;
import java.util.stream.Collectors;

public record UtilisateurDto(
    Long id,
    String nom,
    String prenom,
    String email,
    Set<String> roles,
    /** URL de la photo de profil, ou null : le front affiche alors un avatar avec les initiales. */
    String photoUrl,
    /** Adresse confirmée ? Sinon le front propose de renvoyer le lien (nécessaire pour commenter). */
    boolean emailVerifie
) {
    /** @param uploadsBaseUrl ex. "http://localhost:8081" en dev, "" en prod (URL relative servie par nginx) */
    public static UtilisateurDto from(Utilisateur u, String uploadsBaseUrl) {
        return new UtilisateurDto(
            u.getId(),
            u.getNom(),
            u.getPrenom(),
            u.getEmail(),
            u.getRoles().stream().map(Role::getNom).collect(Collectors.toSet()),
            urlPhoto(u, uploadsBaseUrl),
            u.isEmailVerifie()
        );
    }

    public static String urlPhoto(Utilisateur u, String uploadsBaseUrl) {
        String photo = u.getPhoto();
        return photo == null || photo.isBlank() ? null : uploadsBaseUrl + "/uploads/" + photo;
    }
}
