package com.echomigrant.security;

import com.echomigrant.dto.auth.SessionOuverte;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Cookies qui transportent les jetons de session dans le navigateur. Pour les deux :
 * <ul>
 *   <li>HttpOnly : illisibles par JavaScript, un script injecté (XSS) ne peut pas voler les jetons ;</li>
 *   <li>Secure : envoyés uniquement en HTTPS (les navigateurs l'acceptent aussi sur http://localhost) ;</li>
 *   <li>SameSite=Strict : jamais envoyés par une requête venant d'un autre site (protection CSRF).</li>
 * </ul>
 * Le jeton d'accès (15 min) est envoyé à toute l'API ({@code Path=/api}) ; le jeton de rafraîchissement
 * (7 jours) seulement aux routes d'authentification ({@code Path=/api/auth}) : il voyage le moins possible.
 */
@Component
public class SessionCookie {

    public static final String NOM = "echo_migrant_session";
    public static final String NOM_RAFRAICHISSEMENT = "echo_migrant_refresh";
    private static final String CHEMIN = "/api";
    private static final String CHEMIN_RAFRAICHISSEMENT = "/api/auth";

    private final boolean secure;

    public SessionCookie(@Value("${app.auth.cookie-secure}") boolean secure) {
        this.secure = secure;
    }

    /** Cookies à poser pour une session : l'accès toujours, le rafraîchissement s'il a changé. */
    public List<String> poser(SessionOuverte session) {
        List<String> cookies = new ArrayList<>();
        cookies.add(cookie(NOM, session.jetonAcces(), CHEMIN, session.expirationAcces()).toString());
        if (session.jetonRafraichissement() != null) {
            cookies.add(cookie(NOM_RAFRAICHISSEMENT, session.jetonRafraichissement(), CHEMIN_RAFRAICHISSEMENT,
                session.expirationSession()).toString());
        }
        return cookies;
    }

    /** Cookies vides et déjà expirés : le navigateur supprime les deux cookies de session. */
    public List<String> effacer() {
        return List.of(
            base(NOM, "", CHEMIN).maxAge(0).build().toString(),
            base(NOM_RAFRAICHISSEMENT, "", CHEMIN_RAFRAICHISSEMENT).maxAge(0).build().toString());
    }

    public String lire(HttpServletRequest request) {
        return valeur(request, NOM);
    }

    public String lireRafraichissement(HttpServletRequest request) {
        return valeur(request, NOM_RAFRAICHISSEMENT);
    }

    private ResponseCookie cookie(String nom, String valeur, String chemin, Instant expiration) {
        long secondes = Math.max(0, Duration.between(Instant.now(), expiration).getSeconds());
        return base(nom, valeur, chemin).maxAge(secondes).build();
    }

    private ResponseCookie.ResponseCookieBuilder base(String nom, String valeur, String chemin) {
        return ResponseCookie.from(nom, valeur)
            .httpOnly(true)
            .secure(secure)
            .sameSite("Strict")
            .path(chemin);
    }

    private static String valeur(HttpServletRequest request, String nom) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if (nom.equals(cookie.getName()) && !cookie.getValue().isBlank()) {
                return cookie.getValue();
            }
        }
        return null;
    }
}
