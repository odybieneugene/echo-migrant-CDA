package com.echomigrant.controller;

import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.dto.auth.AuthResponse;
import com.echomigrant.dto.auth.ChangementMotDePasseRequest;
import com.echomigrant.dto.auth.LoginRequest;
import com.echomigrant.dto.auth.RegisterRequest;
import com.echomigrant.dto.auth.SessionOuverte;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.security.SessionCookie;
import com.echomigrant.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final SessionCookie sessionCookie;

    // Le jeton part dans un cookie HttpOnly (voir SessionCookie) ; le corps ne contient que
    // l'utilisateur et la date d'expiration.
    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@Valid @RequestBody RegisterRequest request) {
        SessionOuverte session = authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED)
            .header(HttpHeaders.SET_COOKIE, sessionCookie.creer(session.token(), session.expiration()).toString())
            .body(session.toResponse());
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        SessionOuverte session = authService.login(request, http.getRemoteAddr());
        return ResponseEntity.ok()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.creer(session.token(), session.expiration()).toString())
            .body(session.toResponse());
    }

    /** Supprime le cookie de session. Publique : se déconnecter ne demande pas une session valide. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout() {
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.effacer().toString())
            .build();
    }

    // /api/auth/** est public dans SecurityConfig (register, login) : les routes qui exigent
    // d'être connecté le déclarent ici, sinon un anonyme arriverait avec un utilisateur null.
    @GetMapping("/me")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<UtilisateurDto> me(@AuthenticationPrincipal Utilisateur utilisateur) {
        return ResponseEntity.ok(UtilisateurDto.from(utilisateur));
    }

    @PutMapping("/password")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> changerMotDePasse(@Valid @RequestBody ChangementMotDePasseRequest request,
                                                  @AuthenticationPrincipal Utilisateur utilisateur) {
        authService.changerMotDePasse(utilisateur.getId(), request);
        return ResponseEntity.noContent().build();
    }
}
