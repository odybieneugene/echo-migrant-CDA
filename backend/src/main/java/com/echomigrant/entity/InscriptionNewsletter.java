package com.echomigrant.entity;

import java.util.HexFormat;
import java.security.SecureRandom;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "newsletter_inscriptions")
@Getter
@Setter
@NoArgsConstructor
public class InscriptionNewsletter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** Jeton aléatoire du lien de désinscription (V10), mis dans chaque email envoyé. */
    @Column(name = "jeton_desinscription", nullable = false, unique = true, length = 64)
    private String jetonDesinscription;

    private static final SecureRandom ALEA = new SecureRandom();

    public InscriptionNewsletter(String email) {
        this.email = email;
        byte[] octets = new byte[32];
        ALEA.nextBytes(octets);
        this.jetonDesinscription = HexFormat.of().formatHex(octets);
    }

    @PrePersist
    void prePersist() {
        this.createdAt = LocalDateTime.now();
    }
}
