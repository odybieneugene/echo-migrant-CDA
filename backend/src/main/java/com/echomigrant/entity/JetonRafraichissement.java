package com.echomigrant.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** Jeton de rafraîchissement d'une session (voir V8__jetons_rafraichissement.sql). */
@Entity
@Table(name = "jetons_rafraichissement")
@Getter
@Setter
@NoArgsConstructor
public class JetonRafraichissement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Supprimer un utilisateur supprime ses jetons (ON DELETE CASCADE, aussi généré pour la base H2 des tests)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur utilisateur;

    /** Empreinte SHA-256 (hexadécimal) du jeton : le jeton lui-même n'est jamais stocké. */
    @Column(nullable = false, unique = true, length = 64)
    private String empreinte;

    /** Fin de la session : la rotation ne la prolonge pas (7 jours au plus après la connexion). */
    @Column(name = "expire_le", nullable = false)
    private LocalDateTime expireLe;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @Column(name = "revoque_le")
    private LocalDateTime revoqueLe;

    /** Empreinte du jeton qui l'a remplacé (rotation) ; null s'il n'a pas été remplacé. */
    @Column(name = "remplace_par", length = 64)
    private String remplacePar;

    public boolean estRevoque() {
        return revoqueLe != null;
    }
}
