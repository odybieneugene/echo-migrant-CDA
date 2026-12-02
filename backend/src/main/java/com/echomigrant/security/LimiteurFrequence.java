package com.echomigrant.security;

import com.echomigrant.exception.TropDeTentativesException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite la fréquence d'une action (anti-spam) : au plus {@code max} fois par {@code periode} pour une
 * même clé (adresse IP, compte...). Au-delà : 429 avec l'en-tête Retry-After.
 * Contrairement à {@link LimiteurConnexions} (qui ne compte que les échecs), chaque action compte.
 * <p>
 * Compteurs en mémoire, suffisants pour une seule instance du backend. Les limites sont réglées dans
 * application.yml (app.limites.*) ; le profil de test les relève, ses tests créant beaucoup de comptes.
 */
@Component
@Slf4j
public class LimiteurFrequence {

    private static final int TAILLE_AVANT_NETTOYAGE = 10_000;

    private final Clock horloge;
    private final Map<String, Fenetre> fenetres = new ConcurrentHashMap<>();

    @Autowired
    public LimiteurFrequence() {
        this(Clock.systemUTC());
    }

    /** Constructeur des tests unitaires : l'horloge permet de simuler l'écoulement du temps. */
    public LimiteurFrequence(Clock horloge) {
        this.horloge = horloge;
    }

    /**
     * Compte une action ; refuse (429) si la limite est déjà atteinte sur la période en cours.
     *
     * @param action nom de l'action, pour le message et les logs (ex. « inscription »)
     * @param cle    qui agit (adresse IP, identifiant de compte...)
     */
    public void consommer(String action, String cle, int max, Duration periode, String messageRefus) {
        if (!essayer(action, cle, max, periode)) {
            Fenetre fenetre = fenetres.get(action + "|" + cle);
            long attente = fenetre == null ? 1
                : Math.max(1, Duration.between(horloge.instant(), fenetre.debut().plus(periode)).toSeconds());
            log.warn("Limite atteinte pour « {} » ({}) : {} par {}", action, cle, max, periode);
            throw new TropDeTentativesException(messageRefus, attente);
        }
    }

    /** Comme {@link #consommer} mais sans exception : faux si la limite est atteinte (refus silencieux). */
    public boolean essayer(String action, String cle, int max, Duration periode) {
        Instant maintenant = horloge.instant();
        nettoyerSiNecessaire(maintenant, periode);
        Fenetre fenetre = fenetres.compute(action + "|" + cle, (k, actuelle) ->
            actuelle == null || actuelle.expiree(maintenant, periode)
                ? new Fenetre(1, maintenant)
                : new Fenetre(actuelle.nombre() + 1, actuelle.debut()));
        return fenetre.nombre() <= max;
    }

    private void nettoyerSiNecessaire(Instant maintenant, Duration periode) {
        if (fenetres.size() > TAILLE_AVANT_NETTOYAGE) {
            fenetres.values().removeIf(f -> f.expiree(maintenant, periode));
        }
    }

    private record Fenetre(int nombre, Instant debut) {
        boolean expiree(Instant maintenant, Duration periode) {
            return !maintenant.isBefore(debut.plus(periode));
        }
    }
}
