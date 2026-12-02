package com.echomigrant.repository;

import com.echomigrant.entity.Utilisateur;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UtilisateurRepository extends JpaRepository<Utilisateur, Long> {
    Optional<Utilisateur> findByEmail(String email);
    boolean existsByEmail(String email);

    /** Mot de passe oublié : l'email saisi peut différer en majuscules de celui de l'inscription. */
    Optional<Utilisateur> findFirstByEmailIgnoreCaseOrderByIdAsc(String email);

    // Requête "exists" en base, au lieu de charger tous les utilisateurs et leurs rôles
    boolean existsByRoles_NomIgnoreCase(String nomRole);

    long countByRoles_NomIgnoreCase(String nomRole);

    /**
     * Liste de l'admin, page par page. motif : texte en minuscules entouré de %, cherché dans
     * « prénom nom » et l'email (null = tous). role : nom en minuscules (null = tous les rôles).
     */
    @Query("""
        select u from Utilisateur u
        where (:motif is null
               or lower(concat(u.prenom, ' ', u.nom)) like :motif
               or lower(u.email) like :motif)
          and (:role is null or exists (select 1 from u.roles r where lower(r.nom) = :role))
        """)
    Page<Utilisateur> rechercher(@Param("motif") String motif, @Param("role") String role, Pageable pageable);
}
