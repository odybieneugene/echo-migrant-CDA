package com.echomigrant.exception;

import lombok.Getter;

/** Connexion refusée temporairement après trop d'échecs (réponse 429 avec l'en-tête Retry-After). */
@Getter
public class TropDeTentativesException extends RuntimeException {

    private final long secondesAvantNouvelEssai;

    public TropDeTentativesException(long secondesAvantNouvelEssai) {
        super("Trop de tentatives de connexion. Réessayez dans "
            + Math.max(1, (secondesAvantNouvelEssai + 59) / 60) + " minute(s).");
        this.secondesAvantNouvelEssai = secondesAvantNouvelEssai;
    }
}
