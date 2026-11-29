package com.echomigrant.dto.auth;

import com.echomigrant.dto.UtilisateurDto;

import java.time.Instant;

/**
 * Résultat interne d'une connexion ou d'une inscription : le jeton (destiné au cookie, jamais au
 * corps de la réponse) et ce que le front a le droit de lire.
 */
public record SessionOuverte(
    String token,
    Instant expiration,
    UtilisateurDto user
) {
    public AuthResponse toResponse() {
        return new AuthResponse(user, expiration.toEpochMilli());
    }
}
