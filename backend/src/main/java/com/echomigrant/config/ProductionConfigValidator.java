package com.echomigrant.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * En production uniquement : refuse de démarrer si un secret est faible ou reste à sa valeur de
 * développement (publiée sur GitHub). Mieux vaut une application qui ne démarre pas qu'une
 * application où n'importe qui peut signer un jeton admin avec la clé connue.
 */
@Component
@Profile("prod")
@Slf4j
public class ProductionConfigValidator {

    static final int LONGUEUR_MIN_SECRET_JWT = 32;   // HMAC-SHA256 : au moins 256 bits
    static final int LONGUEUR_MIN_MOT_DE_PASSE_ADMIN = 12;
    private static final List<String> MARQUEURS_DEV = List.of("changeme", "change-me", "dev-only", "not-for-production");
    private static final List<String> MOTS_DE_PASSE_CONNUS = List.of("ChangeMoi123!", "admin", "password", "echo_migrant");

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @Value("${app.admin.default-password}")
    private String adminPassword;

    @Value("${spring.datasource.password}")
    private String dbPassword;

    @Value("${spring.mail.host}")
    private String mailHost;

    @Value("${app.site-url}")
    private String siteUrl;

    @Value("${spring.mail.properties.mail.smtp.auth}")
    private boolean smtpAuthentification;

    @Value("${spring.mail.username}")
    private String mailUtilisateur;

    @Value("${spring.mail.password}")
    private String mailMotDePasse;

    @PostConstruct
    void verifierAuDemarrage() {
        List<String> problemes = verifier(jwtSecret, adminPassword, dbPassword);
        problemes.addAll(verifierEmails(mailHost, siteUrl));
        problemes.addAll(verifierIdentifiantsSmtp(smtpAuthentification, mailUtilisateur, mailMotDePasse));
        if (!problemes.isEmpty()) {
            throw new IllegalStateException("Configuration de production refusée :\n - " + String.join("\n - ", problemes));
        }
        log.info("Configuration de production vérifiée : secrets présents et non triviaux");
    }

    /** Liste tous les problèmes d'un coup (plutôt que de les découvrir un par un à chaque redémarrage). */
    static List<String> verifier(String jwtSecret, String adminPassword, String dbPassword) {
        List<String> problemes = new ArrayList<>();

        // Cas vécu : secret généré ou .env enregistré sous Windows -> "\r" invisible dans la valeur.
        // Le mot de passe admin enregistré contient alors ce caractère et personne ne peut se connecter.
        signalerCaracteresInvisibles("JWT_SECRET", jwtSecret, problemes);
        signalerCaracteresInvisibles("ADMIN_DEFAULT_PASSWORD", adminPassword, problemes);
        signalerCaracteresInvisibles("DB_PASSWORD", dbPassword, problemes);

        if (jwtSecret.getBytes(StandardCharsets.UTF_8).length < LONGUEUR_MIN_SECRET_JWT) {
            problemes.add("JWT_SECRET trop court (" + LONGUEUR_MIN_SECRET_JWT + " caractères minimum, ex. : openssl rand -base64 48)");
        }
        String secretMinuscule = jwtSecret.toLowerCase(Locale.ROOT);
        if (MARQUEURS_DEV.stream().anyMatch(secretMinuscule::contains)) {
            problemes.add("JWT_SECRET est une valeur de développement : générer un secret aléatoire");
        }

        if (adminPassword.length() < LONGUEUR_MIN_MOT_DE_PASSE_ADMIN) {
            problemes.add("ADMIN_DEFAULT_PASSWORD trop court (" + LONGUEUR_MIN_MOT_DE_PASSE_ADMIN + " caractères minimum)");
        }
        if (MOTS_DE_PASSE_CONNUS.contains(adminPassword)) {
            problemes.add("ADMIN_DEFAULT_PASSWORD est un mot de passe connu (valeur de développement)");
        }

        if (MOTS_DE_PASSE_CONNUS.contains(dbPassword)) {
            problemes.add("DB_PASSWORD est un mot de passe connu (valeur de développement)");
        }
        return problemes;
    }

    /**
     * Sans SMTP, les liens « mot de passe oublié » seraient écrits dans les logs au lieu d'être envoyés ;
     * sans adresse publique en HTTPS, les liens des emails seraient faux ou en clair.
     */
    static List<String> verifierEmails(String mailHost, String siteUrl) {
        List<String> problemes = new ArrayList<>();
        if (mailHost == null || mailHost.isBlank()) {
            problemes.add("MAIL_HOST vide : un serveur SMTP est obligatoire en production (mot de passe oublié, confirmation d'email)");
        }
        if (siteUrl == null || !siteUrl.startsWith("https://")) {
            problemes.add("SITE_URL doit être l'adresse publique du site en https:// (liens des emails)");
        } else if (siteUrl.endsWith("/")) {
            problemes.add("SITE_URL ne doit pas se terminer par / (ex. https://echomigrant.fr)");
        }
        return problemes;
    }

    /**
     * Authentification SMTP activée (cas normal) sans identifiant : chaque envoi échoue (« Authentication failed »)
     * et seul le journal le dit. L'inscription réussit mais l'email de confirmation n'arrive jamais,
     * donc personne ne peut commenter. Vu lors de la répétition de mise en ligne.
     */
    static List<String> verifierIdentifiantsSmtp(boolean authentification, String utilisateur, String motDePasse) {
        List<String> problemes = new ArrayList<>();
        if (authentification && (utilisateur == null || utilisateur.isBlank())) {
            problemes.add("MAIL_USERNAME vide alors que l'authentification SMTP est activée : aucun email ne partirait"
                + " (identifiant du prestataire SMTP, ou MAIL_SMTP_AUTH=false pour un relais sans authentification)");
        }
        if (authentification && (motDePasse == null || motDePasse.isBlank())) {
            problemes.add("MAIL_PASSWORD vide alors que l'authentification SMTP est activée : aucun email ne partirait");
        }
        return problemes;
    }

    private static void signalerCaracteresInvisibles(String nom, String valeur, List<String> problemes) {
        if (valeur.chars().anyMatch(Character::isISOControl) || !valeur.equals(valeur.strip())) {
            problemes.add(nom + " contient un caractère invisible (espace en bord, retour chariot \\r, tabulation...) :"
                + " fichier .env enregistré au format Windows ? Le convertir en fins de ligne LF");
        }
    }
}
