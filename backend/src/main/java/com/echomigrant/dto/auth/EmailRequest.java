package com.echomigrant.dto.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** « Mot de passe oublié » : l'email du compte. */
public record EmailRequest(
    @NotBlank(message = "L'email est obligatoire")
    @Email(message = "Email invalide")
    @Size(max = 255)
    String email
) {}
