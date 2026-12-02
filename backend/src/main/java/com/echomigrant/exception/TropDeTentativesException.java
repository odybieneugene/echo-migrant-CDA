package com.echomigrant.exception;

import lombok.Getter;

/** Connexion refusée temporairement après trop d'échecs (réponse 429 avec l'en-tête Retry-After). */
@Getter
public class TropDeTentativesException extends RuntimeException {

    private final long secondesAvantNouvelEssai;

    public TropDeTentativesException(long secondesAvantNouvelEssai) {
        this("Trop de tentatives de connexion. Réessayez dans "
            + Math.max(1, (secondesAvantNouvelEssai + 59) / 60) + " minute(s).", secondesAvantNouvelEssai);
    }

    /** Autre action limitée (inscription, commentaire...) : voir LimiteurFrequence. */
    public TropDeTentativesException(String message, long secondesAvantNouvelEssai) {
        super(message);
        this.secondesAvantNouvelEssai = secondesAvantNouvelEssai;
    }
}
