package com.echomigrant.dto;

import jakarta.validation.constraints.NotBlank;

/** Nouveau statut d'un article, par son nom : {"statut": "publie"} (brouillon, publie, archive). */
public record StatutRequest(
    @NotBlank(message = "Le statut est obligatoire") String statut
) {
}
