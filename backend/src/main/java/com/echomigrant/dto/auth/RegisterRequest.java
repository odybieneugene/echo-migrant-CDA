package com.echomigrant.dto.auth;

import com.echomigrant.security.MotDePasseRobuste;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record RegisterRequest(
    @NotBlank(message = "Le nom est obligatoire") String nom,
    @NotBlank(message = "Le prénom est obligatoire") String prenom,
    @NotBlank(message = "L'email est obligatoire") @Email(message = "Email invalide") String email,
    @NotBlank(message = "Le mot de passe est obligatoire") @MotDePasseRobuste String password
) {
    // Pas de champ "role" : l'inscription publique donne toujours le rôle lecteur.
    // Un champ "role" envoyé par le client est ignoré (sinon n'importe qui pourrait s'inscrire admin).
}
