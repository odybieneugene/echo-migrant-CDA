package com.echomigrant.dto.auth;

import com.echomigrant.dto.UtilisateurDto;

/**
 * Réponse à la connexion, à l'inscription et au rafraîchissement. Aucun jeton n'y figure : ils sont
 * dans des cookies HttpOnly, que le JavaScript de la page ne peut pas lire.
 *
 * @param expiration      fin de la session (millisecondes depuis 1970) : au-delà, il faut se reconnecter
 * @param expirationAcces fin du jeton d'accès (15 min) : le front rafraîchit la session juste avant
 */
public record AuthResponse(
    UtilisateurDto user,
    long expiration,
    long expirationAcces
) {
}
