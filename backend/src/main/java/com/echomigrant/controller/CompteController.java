package com.echomigrant.controller;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import jakarta.validation.Valid;
import com.echomigrant.service.JetonEmailService;
import com.echomigrant.security.SessionCookie;
import com.echomigrant.dto.SuppressionCompteRequest;
import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.service.UtilisateurService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * Le compte de la personne connectée (page "Mon compte") : sa photo de profil.
 * Pour la photo de quelqu'un d'autre, l'admin passe par /api/utilisateurs/{id}/photo.
 */
@RestController
@RequestMapping("/api/compte")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
public class CompteController {

    private final UtilisateurService utilisateurService;
    private final JetonEmailService jetonEmailService;
    private final SessionCookie sessionCookie;

    /**
     * Supprime son propre compte (droit à l'effacement) après avoir redemandé le mot de passe.
     * Ses commentaires sont supprimés ; ses articles restent, sans auteur. Les cookies sont effacés.
     */
    @DeleteMapping
    public ResponseEntity<Void> supprimerSonCompte(@Valid @RequestBody SuppressionCompteRequest request,
                                                   @AuthenticationPrincipal Utilisateur utilisateur) {
        utilisateurService.supprimerSonCompte(utilisateur.getId(), request.motDePasse());
        return ResponseEntity.noContent()
            .header(HttpHeaders.SET_COOKIE, sessionCookie.effacer().toArray(String[]::new))
            .build();
    }

    /** Renvoie le lien de confirmation de l'adresse email. */
    @PostMapping("/verification-email")
    public ResponseEntity<Map<String, String>> renvoyerVerification(@AuthenticationPrincipal Utilisateur utilisateur) {
        jetonEmailService.renvoyerVerification(utilisateur.getId());
        return ResponseEntity.ok(Map.of("message", "Un nouveau lien vient d'être envoyé à " + utilisateur.getEmail() + "."));
    }

    // POST /api/compte/photo (multipart, champ "photo") -> remplace la photo de profil
    @PostMapping("/photo")
    public UtilisateurDto changerPhoto(@RequestParam("photo") MultipartFile photo,
                                       @AuthenticationPrincipal Utilisateur utilisateur) {
        return utilisateurService.changerPhoto(utilisateur.getId(), photo);
    }

    @DeleteMapping("/photo")
    public UtilisateurDto retirerPhoto(@AuthenticationPrincipal Utilisateur utilisateur) {
        return utilisateurService.retirerPhoto(utilisateur.getId());
    }
}
