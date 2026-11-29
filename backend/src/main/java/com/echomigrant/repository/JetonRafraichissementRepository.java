package com.echomigrant.repository;

import com.echomigrant.entity.JetonRafraichissement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface JetonRafraichissementRepository extends JpaRepository<JetonRafraichissement, Long> {

    /**
     * Verrouille la ligne (SELECT ... FOR UPDATE) : deux rafraîchissements simultanés avec le même
     * jeton sont traités l'un après l'autre, et un seul peut le remplacer.
     * Requête SQL écrite à la main : @Lock produirait "FOR NO KEY UPDATE" (syntaxe PostgreSQL),
     * que la base H2 des tests ne connaît pas ; "FOR UPDATE" fonctionne dans les deux.
     */
    @Query(value = "SELECT * FROM jetons_rafraichissement WHERE empreinte = :empreinte FOR UPDATE", nativeQuery = true)
    Optional<JetonRafraichissement> findByEmpreintePourMiseAJour(@Param("empreinte") String empreinte);

    Optional<JetonRafraichissement> findByEmpreinte(String empreinte);

    /** Ferme toutes les sessions encore ouvertes d'un utilisateur. */
    @Modifying
    @Query("update JetonRafraichissement j set j.revoqueLe = :maintenant "
        + "where j.utilisateur.id = :utilisateurId and j.revoqueLe is null")
    int revoquerTout(@Param("utilisateurId") Long utilisateurId, @Param("maintenant") LocalDateTime maintenant);

    /** Ménage : les jetons expirés ne servent plus, même pas à détecter une réutilisation. */
    @Modifying
    @Query("delete from JetonRafraichissement j where j.utilisateur.id = :utilisateurId and j.expireLe < :maintenant")
    int supprimerExpires(@Param("utilisateurId") Long utilisateurId, @Param("maintenant") LocalDateTime maintenant);
}
