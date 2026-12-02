package com.echomigrant.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.echomigrant.entity.Commentaire;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CommentaireRepository extends JpaRepository<Commentaire, Long> {

    // L'auteur et l'article sont chargés dans la même requête : CommentaireDto lit leurs champs hors
    // transaction (open-in-view désactivé), ce qui provoquerait sinon une LazyInitializationException.
    @EntityGraph(attributePaths = {"utilisateur", "article"})
    List<Commentaire> findByArticleIdOrderByCreatedAtDesc(Long articleId);

    @Override
    @EntityGraph(attributePaths = {"utilisateur", "article"})
    Page<Commentaire> findAll(Pageable pageable);

    @Modifying
    @Query("delete from Commentaire c where c.utilisateur.id = :utilisateurId")
    void supprimerDeLUtilisateur(Long utilisateurId);

    /** Recherche (admin) dans le texte, le nom de l'auteur et le titre de l'article ; motif déjà en minuscules. */
    @EntityGraph(attributePaths = {"utilisateur", "article"})
    @Query("""
        select c from Commentaire c
        where lower(c.contenu) like :motif
           or lower(concat(c.utilisateur.prenom, ' ', c.utilisateur.nom)) like :motif
           or lower(c.article.titre) like :motif""")
    Page<Commentaire> rechercher(String motif, Pageable pageable);
}
