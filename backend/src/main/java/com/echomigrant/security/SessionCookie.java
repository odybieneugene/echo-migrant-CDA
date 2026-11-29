package com.echomigrant.security;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;

/**
 * Cookie qui transporte le JWT dans le navigateur.
 * <ul>
 *   <li>HttpOnly : illisible par JavaScript, un script injecté (XSS) ne peut pas voler le jeton ;</li>
 *   <li>Secure : envoyé uniquement en HTTPS (les navigateurs l'acceptent aussi sur http://localhost) ;</li>
 *   <li>SameSite=Strict : jamais envoyé par une requête venant d'un autre site (protection CSRF) ;</li>
 *   <li>Path=/api : envoyé seulement à l'API, pas pour les pages ni les images.</li>
 * </ul>
 */
@Component
public class SessionCookie {

    public static final String NOM = "echo_migrant_session";
    private static final String CHEMIN = "/api";

    private final boolean secure;

    public SessionCookie(@Value("${app.auth.cookie-secure}") boolean secure) {
        this.secure = secure;
    }

    public ResponseCookie creer(String jeton, Instant expiration) {
        long secondes = Math.max(0, Duration.between(Instant.now(), expiration).getSeconds());
        return base(jeton).maxAge(secondes).build();
    }

    /** Cookie vide et déjà expiré : le navigateur supprime le cookie de session. */
    public ResponseCookie effacer() {
        return base("").maxAge(0).build();
    }

    public String lire(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (NOM.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private ResponseCookie.ResponseCookieBuilder base(String valeur) {
        return ResponseCookie.from(NOM, valeur)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            .path(CHEMIN);
    }
}
