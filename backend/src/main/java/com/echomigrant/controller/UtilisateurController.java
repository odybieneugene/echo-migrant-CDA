package com.echomigrant.controller;

import com.echomigrant.dto.CreationUtilisateurRequest;
import com.echomigrant.dto.PageResponse;
import com.echomigrant.dto.Pagination;
import com.echomigrant.dto.RolesRequest;
import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.service.UtilisateurService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

// Inscription publique : POST /api/auth/register (toujours le rôle lecteur).
// Ce contrôleur est l'administration des comptes : consultation, création d'un compte pour quelqu'un
// (rôle choisi par l'admin), attribution des rôles, suppression.
@RestController
@RequestMapping("/api/utilisateurs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class UtilisateurController {

    private static final int TAILLE_MAX = 100;

    private final UtilisateurService utilisateurService;

    // GET /api/utilisateurs?q=texte&role=redacteur&page=0&taille=20 -> comptes page par page (ordre de création)
    @GetMapping
    public PageResponse<UtilisateurDto> index(
        @RequestParam(required = false) String q,
        @RequestParam(required = false) String role,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int taille
    ) {
        return utilisateurService.rechercher(q, role, Pagination.demande(page, taille, TAILLE_MAX, Sort.by("id")));
    }

    @GetMapping("/{id}")
    public UtilisateurDto show(@PathVariable Long id) {
        return utilisateurService.findById(id);
    }

    // POST /api/utilisateurs -> crée le compte d'une personne, qui n'a pas à s'inscrire elle-même
    @PostMapping
    public ResponseEntity<UtilisateurDto> store(@Valid @RequestBody CreationUtilisateurRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(utilisateurService.create(request));
    }

    // PUT /api/utilisateurs/{id}/roles  {"roles": ["journaliste"]} -> remplace les rôles de l'utilisateur
    @PutMapping("/{id}/roles")
    public UtilisateurDto updateRoles(
        @PathVariable Long id,
        @Valid @RequestBody RolesRequest request,
        @AuthenticationPrincipal Utilisateur adminConnecte
    ) {
        return utilisateurService.updateRoles(id, request.roles(), adminConnecte);
    }

    // L'admin peut changer ou retirer la photo de n'importe qui (ex. photo inappropriée)
    @PostMapping("/{id}/photo")
    public UtilisateurDto changerPhoto(@PathVariable Long id, @RequestParam("photo") MultipartFile photo) {
        return utilisateurService.changerPhoto(id, photo);
    }

    @DeleteMapping("/{id}/photo")
    public UtilisateurDto retirerPhoto(@PathVariable Long id) {
        return utilisateurService.retirerPhoto(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> destroy(@PathVariable Long id, @AuthenticationPrincipal Utilisateur adminConnecte) {
        utilisateurService.delete(id, adminConnecte);
        return ResponseEntity.noContent().build();
    }
}
