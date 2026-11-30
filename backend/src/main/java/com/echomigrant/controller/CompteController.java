package com.echomigrant.controller;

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
