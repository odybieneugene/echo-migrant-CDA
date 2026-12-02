package com.echomigrant.service;

import com.echomigrant.entity.JetonEmail;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.exception.BadRequestException;
import com.echomigrant.repository.JetonEmailRepository;
import com.echomigrant.repository.UtilisateurRepository;
import com.echomigrant.security.LimiteurFrequence;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Liens envoyés par email : confirmation de l'adresse et mot de passe oublié.
 * Chaque lien porte un jeton aléatoire de 256 bits, à usage unique et limité dans le temps ;
 * seule son empreinte SHA-256 est en base. Demander un nouveau lien annule le précédent.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class JetonEmailService {

    static final Duration DUREE_VERIFICATION = Duration.ofHours(48);
    static final Duration DUREE_REINITIALISATION = Duration.ofHours(1);
    private static final Duration HEURE = Duration.ofHours(1);
    private static final SecureRandom ALEA = new SecureRandom();

    private final JetonEmailRepository jetonRepository;
    private final UtilisateurRepository utilisateurRepository;
    private final EnvoiEmailService envoiEmail;
    private final SessionService sessionService;
    private final PasswordEncoder passwordEncoder;
    private final LimiteurFrequence limiteur;

    /** Adresse publique du site (liens des emails), ex. https://echomigrant.fr. */
    @Value("${app.site-url}")
    private String siteUrl;

    @Value("${app.limites.mot-de-passe-oublie-par-ip}")
    private int maxOubliParIp;

    @Value("${app.limites.mot-de-passe-oublie-par-email}")
    private int maxOubliParEmail;

    @Value("${app.limites.renvoi-verification-par-compte}")
    private int maxRenvoiVerification;

    // ---- Confirmation de l'adresse email ----

    /** Envoie (ou renvoie) le lien de confirmation. Sans effet si l'adresse est déjà confirmée. */
    @Transactional
    public void envoyerVerification(Utilisateur utilisateur) {
        if (utilisateur.isEmailVerifie()) {
            return;
        }
        String jeton = creerJeton(utilisateur, JetonEmail.VERIFICATION, DUREE_VERIFICATION);
        envoiEmail.envoyer(utilisateur.getEmail(), "Confirmez votre adresse email — Echo Migrant",
            "Bonjour " + utilisateur.getPrenom() + ",\n\n"
                + "Bienvenue sur Echo Migrant. Pour confirmer votre adresse email (nécessaire pour commenter), "
                + "ouvrez ce lien dans les 48 heures :\n\n"
                + siteUrl + "/verifier-email?jeton=" + jeton + "\n\n"
                + "Si vous n'avez pas créé de compte, ignorez cet email.\n\nL'équipe Echo Migrant");
    }

    /** « Renvoyer le lien » depuis Mon compte (limité, pour ne pas servir à inonder une boîte mail). */
    @Transactional
    public void renvoyerVerification(Long utilisateurId) {
        limiteur.consommer("renvoi-verification", "compte:" + utilisateurId, maxRenvoiVerification, HEURE,
            "Trop de demandes d'envoi. Réessayez dans une heure.");
        Utilisateur utilisateur = utilisateurRepository.findById(utilisateurId)
            .orElseThrow(() -> new BadRequestException("Compte introuvable"));
        envoyerVerification(utilisateur);
    }

    @Transactional
    public void verifierEmail(String jeton) {
        JetonEmail entite = consommer(jeton, JetonEmail.VERIFICATION);
        entite.getUtilisateur().setEmailVerifie(true);
    }

    // ---- Mot de passe oublié ----

    /**
     * Envoie un lien de réinitialisation si un compte existe avec cet email. La réponse est toujours
     * la même (pas de 404 pour un email inconnu) : on ne révèle pas qui a un compte.
     * Limites : par adresse IP (429) et, en silence, par email (pas d'inondation d'une boîte mail).
     */
    @Transactional
    public void demanderReinitialisation(String email, String ip) {
        limiteur.consommer("mot-de-passe-oublie", "ip:" + ip, maxOubliParIp, HEURE,
            "Trop de demandes. Réessayez dans une heure.");
        String normalise = email.trim().toLowerCase(Locale.ROOT);
        if (!limiteur.essayer("mot-de-passe-oublie", "email:" + normalise, maxOubliParEmail, HEURE)) {
            return;
        }
        utilisateurRepository.findFirstByEmailIgnoreCaseOrderByIdAsc(normalise).ifPresentOrElse(utilisateur -> {
            String jeton = creerJeton(utilisateur, JetonEmail.REINITIALISATION, DUREE_REINITIALISATION);
            envoiEmail.envoyer(utilisateur.getEmail(), "Réinitialisation de votre mot de passe — Echo Migrant",
                "Bonjour " + utilisateur.getPrenom() + ",\n\n"
                    + "Une réinitialisation du mot de passe de votre compte Echo Migrant a été demandée. "
                    + "Pour choisir un nouveau mot de passe, ouvrez ce lien dans l'heure :\n\n"
                    + siteUrl + "/reinitialiser-mot-de-passe?jeton=" + jeton + "\n\n"
                    + "Si vous n'êtes pas à l'origine de cette demande, ignorez cet email : "
                    + "votre mot de passe actuel reste valable.\n\nL'équipe Echo Migrant");
        }, () -> log.info("Mot de passe oublié demandé pour un email sans compte"));
    }

    /**
     * Nouveau mot de passe grâce au lien reçu. Toutes les sessions ouvertes sont fermées (si le compte
     * était compromis, l'intrus est déconnecté) ; l'adresse est de fait confirmée.
     */
    @Transactional
    public void reinitialiser(String jeton, String nouveauMotDePasse) {
        JetonEmail entite = consommer(jeton, JetonEmail.REINITIALISATION);
        Utilisateur utilisateur = entite.getUtilisateur();
        utilisateur.setPassword(passwordEncoder.encode(nouveauMotDePasse));
        utilisateur.setEmailVerifie(true);
        sessionService.fermerToutes(utilisateur.getId());
    }

    // ---- Jetons ----

    private String creerJeton(Utilisateur utilisateur, String type, Duration duree) {
        jetonRepository.supprimerPour(utilisateur.getId(), type);
        byte[] octets = new byte[32];
        ALEA.nextBytes(octets);
        String jeton = Base64.getUrlEncoder().withoutPadding().encodeToString(octets);
        JetonEmail entite = new JetonEmail();
        entite.setUtilisateur(utilisateur);
        entite.setType(type);
        entite.setEmpreinte(empreinte(jeton));
        entite.setExpireLe(LocalDateTime.now().plus(duree));
        jetonRepository.save(entite);
        return jeton;
    }

    /** Vérifie le jeton et le supprime (usage unique). Inconnu, déjà utilisé ou expiré : 400. */
    private JetonEmail consommer(String jeton, String type) {
        JetonEmail entite = jetonRepository.findByEmpreinteAndType(empreinte(jeton == null ? "" : jeton), type)
            .orElseThrow(() -> new BadRequestException("Lien invalide ou déjà utilisé. Demandez-en un nouveau."));
        jetonRepository.delete(entite);
        if (entite.getExpireLe().isBefore(LocalDateTime.now())) {
            throw new BadRequestException("Ce lien a expiré. Demandez-en un nouveau.");
        }
        return entite;
    }

    static String empreinte(String jeton) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(jeton.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
