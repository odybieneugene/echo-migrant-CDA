package com.echomigrant.dto.auth;

import com.echomigrant.dto.UtilisateurDto;

/**
 * Réponse à la connexion et à l'inscription. Le jeton n'y figure pas : il est posé dans un cookie
 * HttpOnly, que le JavaScript de la page ne peut pas lire.
 *
 * @param expiration fin de validité de la session (millisecondes depuis 1970), pour que le front
 *                   sache quand la session se termine sans avoir accès au jeton
 */
public record AuthResponse(
    UtilisateurDto user,
    long expiration
) {
}
