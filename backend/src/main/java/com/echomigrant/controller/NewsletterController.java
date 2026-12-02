package com.echomigrant.controller;

import com.echomigrant.dto.InscriptionNewsletterDto;
import com.echomigrant.dto.NewsletterRequest;
import com.echomigrant.dto.PageResponse;
import com.echomigrant.dto.Pagination;
import com.echomigrant.dto.auth.JetonRequest;
import com.echomigrant.service.NewsletterService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/newsletter")
@RequiredArgsConstructor
public class NewsletterController {

    private static final int TAILLE_MAX = 100;

    private final NewsletterService newsletterService;

    /** Public (route ouverte dans SecurityConfig). Toujours 200, que l'email soit nouveau ou déjà inscrit. */
    @PostMapping
    public ResponseEntity<Map<String, String>> inscrire(@Valid @RequestBody NewsletterRequest request,
                                                        HttpServletRequest http) {
        newsletterService.inscrire(request.email(), http.getRemoteAddr());
        return ResponseEntity.ok(Map.of("message", "Inscription à la newsletter enregistrée"));
    }

    /** Public : lien de désinscription des emails. Même réponse si le lien a déjà servi. */
    @PostMapping("/desinscription")
    public ResponseEntity<Map<String, String>> desinscrire(@Valid @RequestBody JetonRequest request) {
        newsletterService.desinscrire(request.jeton());
        return ResponseEntity.ok(Map.of("message", "Vous êtes désinscrit de la newsletter."));
    }

    // GET /api/newsletter?q=texte&page=0&taille=20 -> inscrits page par page, du plus récent au plus ancien
    @GetMapping
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<InscriptionNewsletterDto> index(
        @RequestParam(required = false) String q,
        @RequestParam(defaultValue = "0") int page,
        @RequestParam(defaultValue = "20") int taille
    ) {
        Sort tri = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));
        return newsletterService.rechercher(q, Pagination.demande(page, taille, TAILLE_MAX, tri));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        newsletterService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
