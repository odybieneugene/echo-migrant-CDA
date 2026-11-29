package com.echomigrant.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Identifie l'utilisateur à partir du JWT.
 * <p>
 * Le navigateur l'envoie dans le cookie HttpOnly {@link SessionCookie} ; un autre client (application
 * mobile, tests) peut l'envoyer dans l'en-tête {@code Authorization: Bearer}, qui est prioritaire.
 * <p>
 * Protection CSRF du cookie, en plus de SameSite=Strict : une requête qui modifie des données
 * (POST, PUT, PATCH, DELETE) n'est authentifiée par le cookie que si elle porte l'en-tête
 * {@code X-Requested-With}. Un formulaire d'un autre site ne peut pas ajouter cet en-tête, et un
 * script d'un autre site ne le peut qu'après l'accord CORS, refusé aux origines non autorisées.
 */
@Component
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String EN_TETE_ANTI_CSRF = "X-Requested-With";
    private static final Set<String> METHODES_SANS_EFFET = Set.of("GET", "HEAD", "OPTIONS");

    private final JwtUtil jwtUtil;
    private final UtilisateurDetailsService utilisateurDetailsService;
    private final SessionCookie sessionCookie;

    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain filterChain
    ) throws ServletException, IOException {

        String token = lireJeton(request);

        if (token != null && jwtUtil.isTokenValid(token) && SecurityContextHolder.getContext().getAuthentication() == null) {
            String email = jwtUtil.extractEmail(token);
            UserDetails userDetails = utilisateurDetailsService.loadUserByUsername(email);

            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.getAuthorities()
            );
            authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(authToken);
        }

        filterChain.doFilter(request, response);
    }

    /** Jeton de l'en-tête Authorization, sinon du cookie ; null si aucun jeton utilisable. */
    private String lireJeton(HttpServletRequest request) {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith("Bearer ")) {
            return header.substring(7);
        }

        String jeton = sessionCookie.lire(request);
        if (jeton == null) {
            return null;
        }
        boolean modifiante = !METHODES_SANS_EFFET.contains(request.getMethod().toUpperCase());
        if (modifiante && request.getHeader(EN_TETE_ANTI_CSRF) == null) {
            return null; // requête traitée comme anonyme : 401 si la route exige d'être connecté
        }
        return jeton;
    }
}
