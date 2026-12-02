package com.echomigrant.repository;

import com.echomigrant.entity.JetonEmail;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface JetonEmailRepository extends JpaRepository<JetonEmail, Long> {

    @EntityGraph(attributePaths = "utilisateur")
    Optional<JetonEmail> findByEmpreinteAndType(String empreinte, String type);

    /** Un nouveau lien rend caducs les précédents du même type (seul le dernier email reçu fonctionne). */
    @Modifying
    @Query("delete from JetonEmail j where j.utilisateur.id = :utilisateurId and j.type = :type")
    void supprimerPour(Long utilisateurId, String type);
}
