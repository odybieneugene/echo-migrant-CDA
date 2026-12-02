package com.echomigrant.service;

import com.echomigrant.dto.InscriptionNewsletterDto;
import com.echomigrant.dto.PageResponse;
import com.echomigrant.entity.InscriptionNewsletter;
import com.echomigrant.exception.ResourceNotFoundException;
import com.echomigrant.repository.InscriptionNewsletterRepository;
import com.echomigrant.security.LimiteurFrequence;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class NewsletterService {

    private final InscriptionNewsletterRepository repository;
    private final EnvoiEmailService envoiEmail;
    private final LimiteurFrequence limiteur;

    @Value("${app.site-url}")
    private String siteUrl;

    @Value("${app.limites.newsletter-par-ip}")
    private int maxParIp;

    /**
     * Inscription idempotente : un email déjà inscrit ne crée pas de doublon et la réponse est la même
     * que pour une nouvelle inscription — un visiteur ne peut donc pas tester si un email est déjà dans la liste.
     * Une nouvelle inscription reçoit un email de bienvenue avec son lien de désinscription.
     */
    public void inscrire(String email, String ip) {
        limiteur.consommer("newsletter", "ip:" + ip, maxParIp, Duration.ofHours(1),
            "Trop d'inscriptions depuis cette adresse. Réessayez plus tard.");
        String normalise = email.trim().toLowerCase(Locale.ROOT);
        if (repository.existsByEmail(normalise)) {
            return;
        }
        InscriptionNewsletter inscription;
        try {
            inscription = repository.save(new InscriptionNewsletter(normalise));
        } catch (DataIntegrityViolationException e) {
            // Deux requêtes simultanées avec le même email : la contrainte UNIQUE a joué, l'email est bien inscrit.
            return;
        }
        envoiEmail.envoyer(normalise, "Inscription à la newsletter — Echo Migrant",
            "Bonjour,\n\nVotre inscription à la newsletter d'Echo Migrant est enregistrée.\n\n"
                + "Vous pouvez vous désinscrire à tout moment avec ce lien (il figurera dans chaque newsletter) :\n"
                + lienDesinscription(inscription) + "\n\n"
                + "Si vous n'êtes pas à l'origine de cette inscription, ce même lien vous retire de la liste.\n\n"
                + "L'équipe Echo Migrant");
    }

    /** Lien à mettre dans chaque newsletter envoyée. */
    public String lienDesinscription(InscriptionNewsletter inscription) {
        return siteUrl + "/newsletter/desinscription?jeton=" + inscription.getJetonDesinscription();
    }

    /** Désinscription par le lien de l'email, sans connexion. Idempotente : un lien déjà utilisé répond pareil. */
    @Transactional
    public void desinscrire(String jeton) {
        repository.findByJetonDesinscription(jeton).ifPresent(repository::delete);
    }

    @Transactional(readOnly = true)
    public PageResponse<InscriptionNewsletterDto> rechercher(String recherche, PageRequest pagination) {
        return PageResponse.from((recherche == null || recherche.isBlank()
            ? repository.findAll(pagination)
            : repository.findByEmailContainingIgnoreCase(recherche.trim(), pagination)).map(InscriptionNewsletterDto::from));
    }

    /** Désinscription par l'admin (ex. demande d'effacement RGPD reçue par email). */
    @Transactional
    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Inscription introuvable");
        }
        repository.deleteById(id);
    }
}
