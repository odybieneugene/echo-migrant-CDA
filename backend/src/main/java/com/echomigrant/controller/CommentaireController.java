package com.echomigrant.controller;

import com.echomigrant.dto.CommentaireDto;
import com.echomigrant.dto.CommentaireRequest;
import com.echomigrant.dto.Pagination;
import com.echomigrant.entity.Role;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.service.CommentaireService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/commentaires")
@RequiredArgsConstructor
public class CommentaireController {

    private static final int TAILLE_MAX = 100;

    private final CommentaireService commentaireService;

    // GET /api/commentaires?articleId=X           -> public, si l'article est visible (liste)
    // GET /api/commentaires?q=&page=0&taille=20  -> tous les commentaires du site, paginés : admin (modération)
    @GetMapping
    public Object index(
        @RequestParam(required = false) Long articleId,
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int taille,
        @AuthenticationPrincipal Utilisateur utilisateur
    ) {
        if (articleId != null) {
            return commentaireService.duArticle(articleId, utilisateur);
        }
        if (utilisateur == null || !utilisateur.hasRole(Role.ADMIN)) {
            // Traduit en 401 (anonyme) ou 403 (connecté) par GlobalExceptionHandler
            throw new AccessDeniedException("Liste complète des commentaires réservée à l'admin");
        }
        Pagination.verifier(page, taille, TAILLE_MAX);
        return commentaireService.pageAdmin(q, page, taille);
    }

    @PostMapping
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<CommentaireDto> store(
        @Valid @RequestBody CommentaireRequest request,
        @AuthenticationPrincipal Utilisateur utilisateur
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(commentaireService.publier(request, utilisateur));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> destroy(@PathVariable Long id, @AuthenticationPrincipal Utilisateur utilisateur) {
        commentaireService.supprimer(id, utilisateur);
        return ResponseEntity.noContent().build();
    }
}
