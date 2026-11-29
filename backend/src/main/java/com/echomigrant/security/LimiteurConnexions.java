package com.echomigrant.security;

import com.echomigrant.exception.TropDeTentativesException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limite les tentatives de connexion (protection contre la force brute).
 * <ul>
 *   <li>un même compte depuis une même adresse IP : {@code maxEchecsCompte} échecs, puis blocage ;</li>
 *   <li>une même adresse IP, tous comptes confondus : {@code maxEchecsIp} échecs, puis blocage
 *       (attaque qui essaie un mot de passe courant sur beaucoup de comptes).</li>
 * </ul>
 * Le blocage vise le couple compte + IP et non le compte seul : sinon, n'importe qui pourrait
 * bloquer le compte d'un administrateur en se trompant exprès. Un email inexistant est compté
 * comme les autres, pour ne pas révéler quels comptes existent.
 * <p>
 * Les compteurs sont en mémoire : ils repartent de zéro au redémarrage, ce qui suffit pour une
 * seule instance du backend. L'adresse IP est celle du client réel, transmise par Caddy puis nginx
 * (X-Forwarded-For, lu grâce à {@code server.forward-headers-strategy} en production).
 */
@Component
@Slf4j
public class LimiteurConnexions {

    private static final int TAILLE_AVANT_NETTOYAGE = 10_000;

    private final int maxEchecsCompte;
    private final int maxEchecsIp;
    private final Duration duree;
    private final Clock horloge;
    private final Map<String, Compteur> compteurs = new ConcurrentHashMap<>();

    @Autowired
    public LimiteurConnexions(
        @Value("${app.connexion.max-echecs-compte}") int maxEchecsCompte,
        @Value("${app.connexion.max-echecs-ip}") int maxEchecsIp,
        @Value("${app.connexion.duree-blocage}") Duration duree
    ) {
        this(maxEchecsCompte, maxEchecsIp, duree, Clock.systemUTC());
    }

    /** Constructeur des tests unitaires : l'horloge permet de simuler l'écoulement du temps. */
    public LimiteurConnexions(int maxEchecsCompte, int maxEchecsIp, Duration duree, Clock horloge) {
        this.maxEchecsCompte = maxEchecsCompte;
        this.maxEchecsIp = maxEchecsIp;
        this.duree = duree;
        this.horloge = horloge;
    }

    /** Refuse la tentative (429) si le couple compte + IP ou l'IP est bloqué. */
    public void verifier(String email, String ip) {
        Instant maintenant = horloge.instant();
        long attente = Math.max(
            secondesDeBlocage(cleCompte(email, ip), maxEchecsCompte, maintenant),
            secondesDeBlocage(cleIp(ip), maxEchecsIp, maintenant));
        if (attente > 0) {
            throw new TropDeTentativesException(attente);
        }
    }

    public void enregistrerEchec(String email, String ip) {
        Instant maintenant = horloge.instant();
        nettoyerSiNecessaire(maintenant);
        int echecsCompte = incrementer(cleCompte(email, ip), maintenant);
        int echecsIp = incrementer(cleIp(ip), maintenant);
        if (echecsCompte == maxEchecsCompte || echecsIp == maxEchecsIp) {
            log.warn("Connexion bloquée {} min pour l'adresse {} ({} échecs pour ce compte, {} pour cette adresse)",
                duree.toMinutes(), ip, echecsCompte, echecsIp);
        }
    }

    /** Une connexion réussie remet à zéro le compteur du compte, pas celui de l'adresse IP. */
    public void enregistrerSucces(String email, String ip) {
        compteurs.remove(cleCompte(email, ip));
    }

    private long secondesDeBlocage(String cle, int max, Instant maintenant) {
        Compteur compteur = compteurs.get(cle);
        if (compteur == null || compteur.expire(maintenant, duree) || compteur.echecs() < max) {
            return 0;
        }
        return Math.max(1, Duration.between(maintenant, compteur.debut().plus(duree)).toSeconds());
    }

    private int incrementer(String cle, Instant maintenant) {
        return compteurs.compute(cle, (k, actuel) ->
            actuel == null || actuel.expire(maintenant, duree)
                ? new Compteur(1, maintenant)
                : new Compteur(actuel.echecs() + 1, actuel.debut())
        ).echecs();
    }

    private void nettoyerSiNecessaire(Instant maintenant) {
        if (compteurs.size() > TAILLE_AVANT_NETTOYAGE) {
            compteurs.values().removeIf(c -> c.expire(maintenant, duree));
        }
    }

    private static String cleCompte(String email, String ip) {
        String normalise = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        return "compte:" + normalise + "|" + ip;
    }

    private static String cleIp(String ip) {
        return "ip:" + ip;
    }

    /** Nombre d'échecs depuis le début de la période ; la période dure {@code duree}. */
    private record Compteur(int echecs, Instant debut) {
        boolean expire(Instant maintenant, Duration duree) {
            return !maintenant.isBefore(debut.plus(duree));
        }
    }
}
