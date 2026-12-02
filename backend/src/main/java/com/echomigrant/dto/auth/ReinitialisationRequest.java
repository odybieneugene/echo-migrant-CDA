package com.echomigrant.dto.auth;

import com.echomigrant.security.MotDePasseRobuste;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Nouveau mot de passe choisi grâce au lien « mot de passe oublié ». */
public record ReinitialisationRequest(
    @NotBlank(message = "Le lien est incomplet") @Size(max = 128) String jeton,
    @NotBlank(message = "Le nouveau mot de passe est obligatoire")
    @MotDePasseRobuste String nouveauMotDePasse
) {}
