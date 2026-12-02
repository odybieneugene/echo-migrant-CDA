package com.echomigrant.dto;

import com.echomigrant.entity.Commentaire;

import java.time.LocalDateTime;

public record CommentaireDto(
    Long id,
    String contenu,
    Long articleId,
    String articleTitre,
    Long utilisateurId,
    String utilisateurNomComplet,
    String utilisateurPhotoUrl,
    LocalDateTime createdAt
) {
    public static CommentaireDto from(Commentaire c, String uploadsBaseUrl) {
        return new CommentaireDto(
            c.getId(),
            c.getContenu(),
            c.getArticle().getId(),
            c.getArticle().getTitre(),
            c.getUtilisateur().getId(),
            c.getUtilisateur().getPrenom() + " " + c.getUtilisateur().getNom(),
            UtilisateurDto.urlPhoto(c.getUtilisateur(), uploadsBaseUrl),
            c.getCreatedAt()
        );
    }
}
