package com.echomigrant.security;

import com.echomigrant.exception.TropDeTentativesException;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Tests unitaires : une horloge réglable simule l'écoulement des 15 minutes. */
class LimiteurConnexionsTest {

    private static final String IP = "203.0.113.7";

    /** Horloge dont on avance l'heure à la main. */
    private static final class HorlogeReglable extends Clock {
        private Instant maintenant = Instant.parse("2026-01-01T10:00:00Z");

        void avancer(Duration d) {
            maintenant = maintenant.plus(d);
        }

        @Override public ZoneId getZone() { return ZoneId.of("UTC"); }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return maintenant; }
    }

    private final HorlogeReglable horloge = new HorlogeReglable();
    private final LimiteurConnexions limiteur = new LimiteurConnexions(5, 20, Duration.ofMinutes(15), horloge);

    @Test
    void leBlocageSeLeveApresQuinzeMinutes() {
        echouer("a@b.fr", IP, 5);

        assertThatThrownBy(() -> limiteur.verifier("a@b.fr", IP))
            .isInstanceOf(TropDeTentativesException.class)
            .satisfies(e -> assertThat(((TropDeTentativesException) e).getSecondesAvantNouvelEssai()).isEqualTo(900));

        horloge.avancer(Duration.ofMinutes(14));
        assertThatThrownBy(() -> limiteur.verifier("a@b.fr", IP)).isInstanceOf(TropDeTentativesException.class);

        horloge.avancer(Duration.ofMinutes(1));
        assertThatCode(() -> limiteur.verifier("a@b.fr", IP)).doesNotThrowAnyException();
    }

    @Test
    void lEmailEstNormalise() {
        echouer("Admin@Exemple.fr ", IP, 5);

        assertThatThrownBy(() -> limiteur.verifier("admin@exemple.fr", IP)).isInstanceOf(TropDeTentativesException.class);
    }

    @Test
    void quatreEchecsNeBloquentPas() {
        echouer("a@b.fr", IP, 4);

        assertThatCode(() -> limiteur.verifier("a@b.fr", IP)).doesNotThrowAnyException();
    }

    private void echouer(String email, String ip, int fois) {
        for (int i = 0; i < fois; i++) {
            limiteur.enregistrerEchec(email, ip);
        }
    }
}
