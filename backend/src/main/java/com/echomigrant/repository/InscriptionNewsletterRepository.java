package com.echomigrant.repository;

import java.util.Optional;
import com.echomigrant.entity.InscriptionNewsletter;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InscriptionNewsletterRepository extends JpaRepository<InscriptionNewsletter, Long> {

    boolean existsByEmail(String email);

    Optional<InscriptionNewsletter> findByJetonDesinscription(String jeton);

    /** Liste de l'admin : recherche dans l'email (en base, page par page). */
    Page<InscriptionNewsletter> findByEmailContainingIgnoreCase(String texte, Pageable pageable);
}
