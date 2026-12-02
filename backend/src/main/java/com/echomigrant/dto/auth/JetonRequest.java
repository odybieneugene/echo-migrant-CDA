package com.echomigrant.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Jeton reçu dans un lien d'email (confirmation d'adresse, désinscription de la newsletter). */
public record JetonRequest(
    @NotBlank(message = "Le lien est incomplet") @Size(max = 128) String jeton
) {}
