package com.echomigrant.dto.auth;

import com.echomigrant.dto.UtilisateurDto;

import java.time.Instant;

/**
 * Résultat interne d'une connexion, d'une inscription ou d'un rafraîchissement : les jetons
 * (destinés aux cookies HttpOnly, jamais au corps de la réponse) et ce que le front peut lire.
 *
 * @param jetonAcces            JWT de courte durée (15 min), cookie {@code echo_migrant_session}
 * @param jetonRafraichissement jeton opaque, cookie {@code echo_migrant_refresh} ; null quand le cookie
 *                              actuel reste valable (rafraîchissement simultané de deux onglets)
 * @param expirationSession     fin de la session : au-delà, il faut se reconnecter
 */
public record SessionOuverte(
    String jetonAcces,
    Instant expirationAcces,
    String jetonRafraichissement,
    Instant expirationSession,
    UtilisateurDto user
) {
    public AuthResponse toResponse() {
        return new AuthResponse(user, expirationSession.toEpochMilli(), expirationAcces.toEpochMilli());
    }
}
