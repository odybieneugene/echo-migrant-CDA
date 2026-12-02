package com.echomigrant.dto;

import com.echomigrant.exception.BadRequestException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

/**
 * Paramètres « page » et « taille » des listes paginées (réponse : {@link PageResponse}).
 * Un client ne peut pas demander une page négative ni toute une table d'un coup : 400 sinon.
 */
public final class Pagination {

    private Pagination() {
    }

    /** Vérifie la page (à partir de 0) et la taille (1 à tailleMax), puis construit la demande triée. */
    public static PageRequest demande(int page, int taille, int tailleMax, Sort tri) {
        verifier(page, taille, tailleMax);
        return PageRequest.of(page, taille, tri);
    }

    public static void verifier(int page, int taille, int tailleMax) {
        if (page < 0) {
            throw new BadRequestException("Le numéro de page commence à 0");
        }
        if (taille < 1 || taille > tailleMax) {
            throw new BadRequestException("La taille de page doit être comprise entre 1 et " + tailleMax);
        }
    }
}
