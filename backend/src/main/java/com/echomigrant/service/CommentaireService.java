package com.echomigrant.service;

import com.echomigrant.dto.CommentaireDto;
import com.echomigrant.dto.CommentaireRequest;
import com.echomigrant.dto.PageResponse;
import com.echomigrant.entity.Article;
import com.echomigrant.entity.Commentaire;
import com.echomigrant.entity.Role;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.exception.ResourceNotFoundException;
import com.echomigrant.repository.CommentaireRepository;
import com.echomigrant.security.LimiteurFrequence;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.List;
import java.util.Locale;

/**
 * Commentaires : lecture publique sous un article visible, publication par un compte à l'email confirmé
 * (anti-spam, avec une limite de fréquence), suppression par l'auteur ou l'admin, liste paginée pour l'admin.
 */
@Service
@RequiredArgsConstructor
public class CommentaireService {

    private static final Duration PERIODE_LIMITE = Duration.ofMinutes(10);

    private final CommentaireRepository commentaireRepository;
    private final ArticleService articleService;
    private final LimiteurFrequence limiteur;

    @Value("${app.uploads.base-url}")
    private String uploadsBaseUrl;

    @Value("${app.limites.commentaires-par-compte}")
    private int maxCommentaires;

    /** Commentaires d'un article, s'il est visible pour cette personne (pas un brouillon pour un visiteur). */
    @Transactional(readOnly = true)
    public List<CommentaireDto> duArticle(Long articleId, Utilisateur utilisateur) {
        articleService.getVisibleOrThrow(articleId, utilisateur);
        return commentaireRepository.findByArticleIdOrderByCreatedAtDesc(articleId).stream().map(this::dto).toList();
    }

    /** Tous les commentaires du site, du plus récent au plus ancien, filtrés par texte, auteur ou article (admin). */
    @Transactional(readOnly = true)
    public PageResponse<CommentaireDto> pageAdmin(String recherche, int page, int taille) {
        String motif = recherche == null || recherche.isBlank()
            ? null : "%" + recherche.trim().toLowerCase(Locale.ROOT) + "%";
        PageRequest pagination = PageRequest.of(page, taille, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.from((motif == null
            ? commentaireRepository.findAll(pagination)
            : commentaireRepository.rechercher(motif, pagination)).map(this::dto));
    }

    @Transactional
    public CommentaireDto publier(CommentaireRequest request, Utilisateur auteur) {
        if (!auteur.isEmailVerifie()) {
            throw new AccessDeniedException("Confirmez votre adresse email pour commenter (lien envoyé à l'inscription)");
        }
        limiteur.consommer("commentaire", "compte:" + auteur.getId(), maxCommentaires, PERIODE_LIMITE,
            "Vous commentez trop vite. Réessayez dans quelques minutes.");
        // On ne peut commenter qu'un article visible (pas un brouillon deviné par son id)
        Article article = articleService.getVisibleOrThrow(request.articleId(), auteur);

        Commentaire commentaire = new Commentaire();
        commentaire.setContenu(request.contenu().trim());
        commentaire.setArticle(article);
        commentaire.setUtilisateur(auteur);
        return dto(commentaireRepository.save(commentaire));
    }

    @Transactional
    public void supprimer(Long id, Utilisateur utilisateur) {
        Commentaire commentaire = commentaireRepository.findById(id)
            .orElseThrow(() -> ResourceNotFoundException.of("Commentaire", id));
        boolean estAuteur = commentaire.getUtilisateur().getId().equals(utilisateur.getId());
        if (!estAuteur && !utilisateur.hasRole(Role.ADMIN)) {
            // Réponse 403 au format ApiError, comme les autres erreurs (via GlobalExceptionHandler)
            throw new AccessDeniedException("Seul l'auteur du commentaire ou un admin peut le supprimer");
        }
        commentaireRepository.delete(commentaire);
    }

    private CommentaireDto dto(Commentaire commentaire) {
        return CommentaireDto.from(commentaire, uploadsBaseUrl);
    }
}
