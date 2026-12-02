package com.echomigrant;

import com.echomigrant.entity.Article;
import com.echomigrant.entity.Commentaire;
import com.echomigrant.entity.Utilisateur;
import com.echomigrant.repository.ArticleRepository;
import com.echomigrant.repository.CommentaireRepository;
import com.echomigrant.repository.StatutRepository;
import com.echomigrant.repository.UtilisateurRepository;
import com.echomigrant.security.SessionCookie;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Accès aux ressources d'un autre utilisateur : 403 avec un corps ApiError explicite
 * (et non 400, ni un 403 sans corps).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AccesRessourcesIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ArticleRepository articleRepository;
    @Autowired private StatutRepository statutRepository;
    @Autowired private CommentaireRepository commentaireRepository;
    @Autowired private UtilisateurRepository utilisateurRepository;

    @Test
    void ping_public_verifieLaBase() throws Exception {
        mockMvc.perform(get("/api/ping"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.statut").value("ok"));
    }

    @Test
    void donsEtAbonnements_sansPaiement_nExistentPlus() throws Exception {
        // Ces routes enregistraient un don ou un abonnement sans aucun paiement : retirées
        String token = inscrire("dons.retires@example.com");
        for (String route : new String[] {"/api/dons", "/api/abonnements", "/api/medias", "/api/auteurs"}) {
            mockMvc.perform(post(route).header("Authorization", "Bearer " + token)
                    .contentType("application/json").content("{\"montant\": 50}"))
                .andExpect(status().isNotFound());
        }
    }

    @Test
    void commentaireDUnAutre_suppression_403AvecCorpsJson() throws Exception {
        Long commentaireId = creerCommentaireDeLAdmin();
        String token = inscrire("autre.commentaire@example.com");

        mockMvc.perform(delete("/api/commentaires/" + commentaireId).header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.status").value(403))
            .andExpect(jsonPath("$.message").value("Seul l'auteur du commentaire ou un admin peut le supprimer"));
    }

    @Test
    void refusParRole_garde_leMessageGenerique() throws Exception {
        String token = inscrire("lecteur.role@example.com");

        mockMvc.perform(get("/api/utilisateurs").header("Authorization", "Bearer " + token))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.message").value("Accès refusé : rôle insuffisant"));
    }

    private Long creerCommentaireDeLAdmin() {
        Article article = new Article();
        article.setTitre("Article commenté");
        article.setStatut(statutRepository.findByNomIgnoreCase("publie").orElseThrow());
        article = articleRepository.save(article);

        Utilisateur admin = utilisateurRepository.findByEmail("admin@echomigrant.local").orElseThrow();
        Commentaire commentaire = new Commentaire();
        commentaire.setContenu("Commentaire de l'admin");
        commentaire.setArticle(article);
        commentaire.setUtilisateur(admin);
        return commentaireRepository.save(commentaire).getId();
    }

    private String inscrire(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "Test", "prenom", "Utilisateur", "email", email, "password", "motdepasse123"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getCookie(SessionCookie.NOM).getValue();
    }
}
