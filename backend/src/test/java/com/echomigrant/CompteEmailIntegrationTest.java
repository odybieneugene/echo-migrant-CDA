package com.echomigrant;

import com.echomigrant.entity.Article;
import com.echomigrant.entity.Commentaire;
import com.echomigrant.repository.ArticleRepository;
import com.echomigrant.repository.CommentaireRepository;
import com.echomigrant.repository.InscriptionNewsletterRepository;
import com.echomigrant.repository.StatutRepository;
import com.echomigrant.repository.UtilisateurRepository;
import com.echomigrant.security.SessionCookie;
import com.echomigrant.service.EnvoiEmailService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Emails liés aux comptes : confirmation de l'adresse, mot de passe oublié, suppression de son compte,
 * désinscription de la newsletter. Sans serveur SMTP, les emails sont gardés en mémoire (EnvoiEmailService).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class CompteEmailIntegrationTest {

    private static final String MOT_DE_PASSE = "motdepasse123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private EnvoiEmailService emails;
    @Autowired private UtilisateurRepository utilisateurRepository;
    @Autowired private ArticleRepository articleRepository;
    @Autowired private CommentaireRepository commentaireRepository;
    @Autowired private StatutRepository statutRepository;
    @Autowired private InscriptionNewsletterRepository newsletterRepository;

    // ---- Confirmation de l'adresse ----

    @Test
    void inscription_envoieUnLienDeConfirmation_aUsageUnique() throws Exception {
        String email = "confirmation@example.com";
        String jetonSession = inscrire(email);

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jetonSession))
            .andExpect(jsonPath("$.emailVerifie").value(false));
        String jeton = EmailsDeTest.jetonDuDernier(emails, email);
        assertThat(EmailsDeTest.dernier(emails, email).orElseThrow().texte()).contains("/verifier-email?jeton=");

        poster("/api/auth/verifier-email", Map.of("jeton", jeton)).andExpect(status().isOk());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jetonSession))
            .andExpect(jsonPath("$.emailVerifie").value(true));

        // Usage unique ; un jeton inventé est refusé de la même façon
        poster("/api/auth/verifier-email", Map.of("jeton", jeton)).andExpect(status().isBadRequest());
        poster("/api/auth/verifier-email", Map.of("jeton", "invente")).andExpect(status().isBadRequest());
    }

    @Test
    void renvoyerLeLien_remplaceLePrecedent() throws Exception {
        String email = "renvoi@example.com";
        String jetonSession = inscrire(email);
        String premier = EmailsDeTest.jetonDuDernier(emails, email);

        mockMvc.perform(post("/api/compte/verification-email").header("Authorization", "Bearer " + jetonSession))
            .andExpect(status().isOk());
        String second = EmailsDeTest.jetonDuDernier(emails, email);

        assertThat(second).isNotEqualTo(premier);
        poster("/api/auth/verifier-email", Map.of("jeton", premier)).andExpect(status().isBadRequest());
        poster("/api/auth/verifier-email", Map.of("jeton", second)).andExpect(status().isOk());
    }

    // ---- Mot de passe oublié ----

    @Test
    void motDePasseOublie_memeReponse_quEmailConnuOuNon() throws Exception {
        String email = "oubli@example.com";
        inscrire(email);
        int avant = emails.derniersEmails().size();

        String reponseInconnu = poster("/api/auth/mot-de-passe-oublie", Map.of("email", "personne.inconnue@example.com"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(emails.derniersEmails()).hasSize(avant);   // rien envoyé

        String reponseConnu = poster("/api/auth/mot-de-passe-oublie", Map.of("email", "OUBLI@example.com"))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(reponseConnu).isEqualTo(reponseInconnu);   // on ne révèle pas qui a un compte
        assertThat(EmailsDeTest.dernier(emails, email).orElseThrow().texte()).contains("/reinitialiser-mot-de-passe?jeton=");
    }

    @Test
    void reinitialisation_changeLeMotDePasse_etFermeLesSessions() throws Exception {
        String email = "reinit@example.com";
        MvcResult inscription = inscrireResultat(email);
        Cookie rafraichissement = inscription.getResponse().getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        poster("/api/auth/mot-de-passe-oublie", Map.of("email", email)).andExpect(status().isOk());
        String jeton = EmailsDeTest.jetonDuDernier(emails, email);

        // Mot de passe trop faible : refusé, et le lien reste valable
        poster("/api/auth/reinitialiser-mot-de-passe", Map.of("jeton", jeton, "nouveauMotDePasse", "court"))
            .andExpect(status().isBadRequest());
        poster("/api/auth/reinitialiser-mot-de-passe", Map.of("jeton", jeton, "nouveauMotDePasse", "NouveauSecret2026!"))
            .andExpect(status().isOk());

        // L'ancienne session ne peut plus être prolongée ; l'ancien mot de passe ne marche plus
        mockMvc.perform(post("/api/auth/refresh").cookie(rafraichissement).header("X-Requested-With", "XMLHttpRequest"))
            .andExpect(status().isUnauthorized());
        connexion(email, MOT_DE_PASSE, "198.51.100.71").andExpect(status().isUnauthorized());
        connexion(email, "NouveauSecret2026!", "198.51.100.71").andExpect(status().isOk());

        // Lien à usage unique
        poster("/api/auth/reinitialiser-mot-de-passe", Map.of("jeton", jeton, "nouveauMotDePasse", "EncoreAutre2026!"))
            .andExpect(status().isBadRequest());
    }

    // ---- Suppression de son compte ----

    @Test
    void supprimerSonCompte_motDePasseRedemande_articlesGardes_commentairesSupprimes() throws Exception {
        String email = "depart@example.com";
        String jeton = inscrire(email);
        var utilisateur = utilisateurRepository.findByEmail(email).orElseThrow();

        Article article = new Article();
        article.setTitre("Article écrit avant de partir");
        article.setStatut(statutRepository.findByNomIgnoreCase("publie").orElseThrow());
        article.setUtilisateur(utilisateur);
        article = articleRepository.save(article);
        Commentaire commentaire = new Commentaire();
        commentaire.setContenu("Mon dernier commentaire");
        commentaire.setArticle(article);
        commentaire.setUtilisateur(utilisateur);
        commentaire = commentaireRepository.save(commentaire);

        mockMvc.perform(delete("/api/compte").header("Authorization", "Bearer " + jeton)
                .contentType("application/json").content("{\"motDePasse\": \"mauvais\"}"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Mot de passe incorrect"));

        mockMvc.perform(delete("/api/compte").header("Authorization", "Bearer " + jeton)
                .contentType("application/json").content("{\"motDePasse\": \"" + MOT_DE_PASSE + "\"}"))
            .andExpect(status().isNoContent())
            .andExpect(header().stringValues("Set-Cookie", org.hamcrest.Matchers.hasItem(containsString("Max-Age=0"))));

        assertThat(utilisateurRepository.findByEmail(email)).isEmpty();
        assertThat(commentaireRepository.findById(commentaire.getId())).isEmpty();
        assertThat(articleRepository.findById(article.getId())).isPresent();
        connexion(email, MOT_DE_PASSE, "198.51.100.72").andExpect(status().isUnauthorized());
    }

    // ---- Newsletter ----

    @Test
    void newsletter_lienDeDesinscription_dansLEmail() throws Exception {
        String email = "abonne.desinscription@example.com";
        poster("/api/newsletter", Map.of("email", email)).andExpect(status().isOk());
        String jeton = EmailsDeTest.jetonDuDernier(emails, email);
        assertThat(newsletterRepository.existsByEmail(email)).isTrue();

        poster("/api/newsletter/desinscription", Map.of("jeton", jeton)).andExpect(status().isOk());
        assertThat(newsletterRepository.existsByEmail(email)).isFalse();
        // Lien déjà utilisé : même réponse (idempotent)
        poster("/api/newsletter/desinscription", Map.of("jeton", jeton)).andExpect(status().isOk());
    }

    // ---- utilitaires ----

    private String inscrire(String email) throws Exception {
        return inscrireResultat(email).getResponse().getCookie(SessionCookie.NOM).getValue();
    }

    private MvcResult inscrireResultat(String email) throws Exception {
        return poster("/api/auth/register", Map.of("nom", "Test", "prenom", "Compte", "email", email, "password", MOT_DE_PASSE))
            .andExpect(status().isCreated()).andReturn();
    }

    private org.springframework.test.web.servlet.ResultActions connexion(String email, String motDePasse, String ip) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
            .with(r -> { r.setRemoteAddr(ip); return r; })
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of("email", email, "password", motDePasse))));
    }

    private org.springframework.test.web.servlet.ResultActions poster(String url, Map<String, ?> corps) throws Exception {
        return mockMvc.perform(post(url).contentType("application/json").content(objectMapper.writeValueAsString(corps)));
    }
}
