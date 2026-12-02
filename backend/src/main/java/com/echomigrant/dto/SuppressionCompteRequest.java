package com.echomigrant.dto;

import jakarta.validation.constraints.NotBlank;

/** Suppression de son propre compte : le mot de passe est redemandé (un ordinateur laissé ouvert ne suffit pas). */
public record SuppressionCompteRequest(
    @NotBlank(message = "Le mot de passe est obligatoire") String motDePasse
) {}
