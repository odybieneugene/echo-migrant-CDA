package com.echomigrant.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.time.LocalDateTime;

/** Jeton à usage unique envoyé par email (voir V10__emails_et_comptes.sql). */
@Entity
@Table(name = "jetons_email")
@Getter
@Setter
@NoArgsConstructor
public class JetonEmail {

    public static final String VERIFICATION = "verification";
    public static final String REINITIALISATION = "reinitialisation";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "utilisateur_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Utilisateur utilisateur;

    /** {@link #VERIFICATION} ou {@link #REINITIALISATION}. */
    @Column(nullable = false, length = 20)
    private String type;

    /** Empreinte SHA-256 du jeton : le jeton lui-même n'existe que dans l'email. */
    @Column(nullable = false, unique = true, length = 64)
    private String empreinte;

    @Column(name = "expire_le", nullable = false)
    private LocalDateTime expireLe;

    @Column(name = "cree_le", nullable = false, updatable = false)
    private LocalDateTime creeLe;

    @PrePersist
    void prePersist() {
        this.creeLe = LocalDateTime.now();
    }
}
