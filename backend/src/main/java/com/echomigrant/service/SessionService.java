package com.echomigrant.service;

import com.echomigrant.dto.UtilisateurDto;
import com.echomigrant.dto.auth.SessionOuverte;
import com.echomigrant.entity.JetonRafraichissement;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.exception.SessionInvalideException;
import com.echomigrant.repository.JetonRafraichissementRepository;
import com.echomigrant.security.JwtUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Sessions : un jeton d'accès court (JWT, 15 min) et un jeton de rafraîchissement (7 jours au plus).
 * <p>
 * Le jeton de rafraîchissement est un nombre aléatoire de 256 bits ; la base n'en garde que l'empreinte
 * SHA-256. À chaque rafraîchissement il est remplacé (rotation). Présenter un jeton déjà remplacé
 * signifie qu'il a été copié : toutes les sessions de l'utilisateur sont alors fermées. Exception :
 * dans les {@code delaiGrace} qui suivent le remplacement, c'est le cas normal de deux onglets qui
 * rafraîchissent en même temps ; on renvoie alors seulement un nouveau jeton d'accès.
 */
@Service
@Slf4j
public class SessionService {

    private static final SecureRandom ALEA = new SecureRandom();

    private final JetonRafraichissementRepository jetonRepository;
    private final JwtUtil jwtUtil;
    private final Duration dureeSession;
    private final Duration delaiGrace;

    /** Préfixe des URLs de fichiers envoyés (photos de profil) : voir app.uploads.base-url. */
    @Value("${app.uploads.base-url}")
    private String uploadsBaseUrl;

    public SessionService(
        JetonRafraichissementRepository jetonRepository,
        JwtUtil jwtUtil,
        @Value("${app.auth.duree-session}") Duration dureeSession,
        @Value("${app.auth.delai-grace-rafraichissement}") Duration delaiGrace
    ) {
        this.jetonRepository = jetonRepository;
        this.jwtUtil = jwtUtil;
        this.dureeSession = dureeSession;
        this.delaiGrace = delaiGrace;
    }

    /** Nouvelle session après connexion ou inscription. */
    @Transactional
    public SessionOuverte ouvrir(Utilisateur utilisateur) {
        LocalDateTime maintenant = LocalDateTime.now();
        jetonRepository.supprimerExpires(utilisateur.getId(), maintenant);
        String jeton = genererJeton();
        enregistrer(utilisateur, jeton, maintenant.plus(dureeSession), maintenant);
        return session(utilisateur, jeton, maintenant.plus(dureeSession));
    }

    /**
     * Échange un jeton de rafraîchissement contre un nouveau jeton d'accès et un nouveau jeton de
     * rafraîchissement. Pas d'annulation de la transaction sur SessionInvalideException : la
     * fermeture des sessions après une réutilisation doit rester enregistrée.
     */
    @Transactional(noRollbackFor = SessionInvalideException.class)
    public SessionOuverte rafraichir(String jeton) {
        if (jeton == null || jeton.isBlank()) {
            throw new SessionInvalideException();
        }
        LocalDateTime maintenant = LocalDateTime.now();
        JetonRafraichissement actuel = jetonRepository.findByEmpreintePourMiseAJour(empreinte(jeton))
            .orElseThrow(SessionInvalideException::new);
        Utilisateur utilisateur = actuel.getUtilisateur();

        if (!actuel.getExpireLe().isAfter(maintenant)) {
            throw new SessionInvalideException();
        }
        if (actuel.estRevoque()) {
            if (rafraichissementSimultane(actuel, maintenant)) {
                return session(utilisateur, null, actuel.getExpireLe());
            }
            if (actuel.getRemplacePar() != null) {
                int fermees = jetonRepository.revoquerTout(utilisateur.getId(), maintenant);
                log.warn("Jeton de rafraîchissement réutilisé après remplacement (vol probable) : "
                    + "{} session(s) de l'utilisateur {} fermée(s)", fermees, utilisateur.getId());
            }
            throw new SessionInvalideException();
        }

        String nouveau = genererJeton();
        actuel.setRevoqueLe(maintenant);
        actuel.setRemplacePar(empreinte(nouveau));
        // La rotation ne prolonge pas la session : même date de fin que le jeton remplacé
        enregistrer(utilisateur, nouveau, actuel.getExpireLe(), maintenant);
        return session(utilisateur, nouveau, actuel.getExpireLe());
    }

    /** Déconnexion : le jeton de rafraîchissement ne pourra plus servir. */
    @Transactional
    public void fermer(String jeton) {
        if (jeton == null || jeton.isBlank()) {
            return;
        }
        jetonRepository.findByEmpreinte(empreinte(jeton)).ifPresent(j -> {
            if (!j.estRevoque()) {
                j.setRevoqueLe(LocalDateTime.now());
            }
        });
    }

    /** Ferme toutes les sessions de l'utilisateur (changement de mot de passe, vol détecté). */
    @Transactional
    public void fermerToutes(Long utilisateurId) {
        jetonRepository.revoquerTout(utilisateurId, LocalDateTime.now());
    }

    /**
     * Le jeton vient d'être remplacé (moins de delaiGrace) et son remplaçant est toujours actif :
     * deux onglets ont rafraîchi en même temps. Si le remplaçant a été révoqué (déconnexion),
     * l'ancien jeton ne donne plus rien.
     */
    private boolean rafraichissementSimultane(JetonRafraichissement jeton, LocalDateTime maintenant) {
        if (jeton.getRemplacePar() == null || jeton.getRevoqueLe().plus(delaiGrace).isBefore(maintenant)) {
            return false;
        }
        return jetonRepository.findByEmpreinte(jeton.getRemplacePar())
            .map(remplacant -> !remplacant.estRevoque())
            .orElse(false);
    }

    private void enregistrer(Utilisateur utilisateur, String jeton, LocalDateTime expireLe, LocalDateTime maintenant) {
        JetonRafraichissement entite = new JetonRafraichissement();
        entite.setUtilisateur(utilisateur);
        entite.setEmpreinte(empreinte(jeton));
        entite.setExpireLe(expireLe);
        entite.setCreeLe(maintenant);
        jetonRepository.save(entite);
    }

    private SessionOuverte session(Utilisateur utilisateur, String jetonRafraichissement, LocalDateTime finSession) {
        String jetonAcces = jwtUtil.generateToken(utilisateur.getEmail());
        return new SessionOuverte(
            jetonAcces,
            jwtUtil.extractExpiration(jetonAcces),
            jetonRafraichissement,
            finSession.atZone(ZoneId.systemDefault()).toInstant(),
            UtilisateurDto.from(utilisateur, uploadsBaseUrl));
    }

    private static String genererJeton() {
        byte[] octets = new byte[32]; // 256 bits
        ALEA.nextBytes(octets);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
    }

    static String empreinte(String jeton) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}
