package com.echomigrant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CommentaireRequest(
    @NotBlank(message = "Le commentaire ne peut pas être vide")
    @Size(max = 2000, message = "Le commentaire ne peut pas dépasser 2000 caractères")
    String contenu,
    @NotNull(message = "L'article est obligatoire") Long articleId
) {
}
