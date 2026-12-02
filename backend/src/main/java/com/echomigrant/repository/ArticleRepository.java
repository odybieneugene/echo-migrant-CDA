package com.echomigrant.repository;

import org.springframework.data.jpa.repository.Modifying;
import com.echomigrant.entity.Article;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ArticleRepository extends JpaRepository<Article, Long>, JpaSpecificationExecutor<Article> {

    @Query("select a from Article a where a.statut.nom = 'publie' order by a.createdAt desc")
    List<Article> findAllPublies(Pageable pageable);

    List<Article> findAllByOrderByCreatedAtDesc();

    // Utilise l'index idx_articles_est_en_vedette ; en pratique 0 ou 1 article
    List<Article> findByEstEnVedetteTrue();

    /** Compte supprimé : ses articles restent, sans auteur. */
    @Modifying
    @Query("update Article a set a.utilisateur = null where a.utilisateur.id = :utilisateurId")
    void retirerAuteur(Long utilisateurId);

    @Modifying
    @Query(value = "delete from redigers where utilisateur_id = :utilisateurId", nativeQuery = true)
    void retirerCoRedacteur(Long utilisateurId);
}
