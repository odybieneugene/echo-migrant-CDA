package com.echomigrant.security;

import com.echomigrant.exception.TropDeTentativesException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LimiteurFrequenceTest {

    private static final Duration HEURE = Duration.ofHours(1);

    /** Horloge réglable à la main pour simuler l'écoulement du temps. */
    private static final class HorlogeReglable extends Clock {
        private Instant maintenant = Instant.parse("2026-12-02T10:00:00Z");

        void avancer(Duration duree) {
            maintenant = maintenant.plus(duree);
        }

        @Override public Instant instant() { return maintenant; }
        @Override public java.time.ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
    }

    @Test
    void auDelaDeLaLimite_429_puisDeNouveauAutoriseApresLaPeriode() {
        HorlogeReglable horloge = new HorlogeReglable();
        LimiteurFrequence limiteur = new LimiteurFrequence(horloge);

        for (int i = 0; i < 3; i++) {
            limiteur.consommer("inscription", "ip:1", 3, HEURE, "Trop");
        }
        assertThatThrownBy(() -> limiteur.consommer("inscription", "ip:1", 3, HEURE, "Trop d'inscriptions"))
            .isInstanceOf(TropDeTentativesException.class)
            .hasMessage("Trop d'inscriptions")
            .satisfies(e -> assertThat(((TropDeTentativesException) e).getSecondesAvantNouvelEssai()).isEqualTo(3600));

        horloge.avancer(Duration.ofMinutes(30));
        assertThat(limiteur.essayer("inscription", "ip:1", 3, HEURE)).isFalse();
        horloge.avancer(Duration.ofMinutes(30));
        assertThat(limiteur.essayer("inscription", "ip:1", 3, HEURE)).isTrue();
    }

    @Test
    void clesEtActionsIndependantes() {
        LimiteurFrequence limiteur = new LimiteurFrequence(new HorlogeReglable());
        assertThat(limiteur.essayer("commentaire", "compte:1", 1, HEURE)).isTrue();
        assertThat(limiteur.essayer("commentaire", "compte:1", 1, HEURE)).isFalse();
        assertThat(limiteur.essayer("commentaire", "compte:2", 1, HEURE)).isTrue();
        assertThat(limiteur.essayer("newsletter", "compte:1", 1, HEURE)).isTrue();
    }
}
