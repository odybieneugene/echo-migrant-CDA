package com.echomigrant.dto;

import com.echomigrant.security.MotDePasseRobuste;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

/**
 * Compte créé par l'admin pour quelqu'un d'autre (POST /api/utilisateurs) : la personne n'a pas
 * besoin de s'inscrire. L'admin choisit le rôle et un mot de passe de départ, que la personne
 * pourra changer ensuite depuis "Mon compte".
 */
public record CreationUtilisateurRequest(
    @NotBlank(message = "Le nom est obligatoire") String nom,
    @NotBlank(message = "Le prénom est obligatoire") String prenom,
    @NotBlank(message = "L'email est obligatoire") @Email(message = "Email invalide") String email,
    @NotBlank(message = "Le rôle est obligatoire") String role,
    @NotBlank(message = "Le mot de passe est obligatoire") @MotDePasseRobuste String password
) {
}
