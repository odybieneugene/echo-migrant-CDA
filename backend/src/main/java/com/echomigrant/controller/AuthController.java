package com.echomigrant.controller;

import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.dto.auth.AuthResponse;
import com.echomigrant.dto.auth.ChangementMotDePasseRequest;
import com.echomigrant.dto.auth.LoginRequest;
import com.echomigrant.dto.auth.RegisterRequest;
import com.echomigrant.dto.auth.SessionOuverte;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.security.JwtAuthenticationFilter;
import com.echomigrant.security.SessionCookie;
import com.echomigrant.service.AuthService;
import com.echomigrant.service.SessionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/**
 * Les jetons partent dans des cookies HttpOnly (voir SessionCookie) ; le corps des réponses ne contient
 * que l'utilisateur et les dates d'expiration.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SessionService sessionService;
    private final SessionCookie sessionCookie;

    /** Préfixe des URLs de fichiers envoyés (photos de profil) : voir app.uploads.base-url. */
    @Value("${app.uploads.base-url}")
    private String uploadsBaseUrl;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        SessionOuverte session = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE, sessionCookie.poser(session).toArray(String[]::new))
            .body(session.toResponse());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        SessionOuverte session = authService.login(request, http.getRemoteAddr());
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.poser(session).toArray(String[]::new))
            .body(session.toResponse());
    }

    /**
     * Nouveau jeton d'accès (15 min) contre le jeton de rafraîchissement, qui est remplacé au passage.
     * Comme toute requête qui s'appuie sur un cookie pour modifier un état, elle exige l'en-tête
     * anti-CSRF X-Requested-With.
     */
    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(HttpServletRequest http) {
        if (http.getHeader(JwtAuthenticationFilter.EN_TETE_ANTI_CSRF) == null) {
            throw new AccessDeniedException("En-tête X-Requested-With manquant");
        }
        SessionOuverte session = sessionService.rafraichir(sessionCookie.lireRafraichissement(http));
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.poser(session).toArray(String[]::new))
            .body(session.toResponse());
    }

    /**
     * Ferme la session (le jeton de rafraîchissement est révoqué en base) et efface les cookies.
     * Publique : se déconnecter ne demande pas une session valide.
     */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest http) {
        sessionService.fermer(sessionCookie.lireRafraichissement(http));
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.effacer().toArray(String[]::new))
            .build();
    }

    // /api/auth/** est public dans SecurityConfig (register, login) : les routes qui exigent
    // d'être connecté le déclarent ici, sinon un anonyme arriverait avec un utilisateur null.
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UtilisateurDto> me(@AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(UtilisateurDto.from(utilisateur, uploadsBaseUrl));
    }

    /**
     * Après le changement, toutes les autres sessions (autres appareils, ou personne qui connaissait
     * l'ancien mot de passe) sont fermées ; celle-ci reçoit de nouveaux jetons.
     */
    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changerMotDePasse(@Valid @RequestBody ChangementMotDePasseRequest request,
                                                  @AuthenticationPrincipal Utilisateur utilisateur) {
        SessionOuverte session = authService.changerMotDePasse(utilisateur.getId(), request);
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.poser(session).toArray(String[]::new))
            .build();
    }
}
