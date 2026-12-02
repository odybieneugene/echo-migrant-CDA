package com.echomigrant.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Envoi des emails (texte brut). Avec un serveur SMTP configuré (spring.mail.host, obligatoire en
 * production : voir ProductionConfigValidator), l'email part réellement. Sans SMTP (développement,
 * tests), il est seulement écrit dans les logs et gardé en mémoire : les tests y lisent les liens.
 * <p>
 * Un échec d'envoi est loggué sans faire échouer la requête : l'utilisateur peut redemander un lien.
 */
@Service
@Slf4j
public class EnvoiEmailService {

    /** Email envoyé (ou simulé). */
    public record Email(String destinataire, String sujet, String texte) {
    }

    private static final int EMAILS_GARDES = 50;

    private final ObjectProvider<JavaMailSender> expediteurSmtp;
    private final boolean smtpConfigure;
    private final String adresseExpediteur;
    private final List<Email> derniers = Collections.synchronizedList(new ArrayList<>());

    public EnvoiEmailService(ObjectProvider<JavaMailSender> expediteurSmtp,
                             @Value("${spring.mail.host}") String hoteSmtp,
                             @Value("${app.email.expediteur}") String adresseExpediteur) {
        this.expediteurSmtp = expediteurSmtp;
        // MAIL_HOST vide en développement : Spring crée quand même un JavaMailSender, mais sans serveur
        this.smtpConfigure = !hoteSmtp.isBlank();
        this.adresseExpediteur = adresseExpediteur;
    }

    public void envoyer(String destinataire, String sujet, String texte) {
        JavaMailSender smtp = smtpConfigure ? expediteurSmtp.getIfAvailable() : null;
        if (smtp == null) {
            // Développement uniquement (la production exige un SMTP) : le lien est visible dans les logs
            log.info("Email non envoyé (pas de serveur SMTP configuré) à {} : {}\n{}", destinataire, sujet, texte);
            garder(new Email(destinataire, sujet, texte));
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(adresseExpediteur);
        message.setTo(destinataire);
        message.setSubject(sujet);
        message.setText(texte);
        try {
            smtp.send(message);
        } catch (MailException e) {
            log.error("Échec de l'envoi de l'email « {} » : {}", sujet, e.getMessage());
        }
    }

    /** Emails simulés les plus récents, du plus ancien au plus récent (sans SMTP seulement). */
    public List<Email> derniersEmails() {
        synchronized (derniers) {
            return List.copyOf(derniers);
        }
    }

    private void garder(Email email) {
        synchronized (derniers) {
            derniers.add(email);
            if (derniers.size() > EMAILS_GARDES) {
                derniers.remove(0);
            }
        }
    }
}
