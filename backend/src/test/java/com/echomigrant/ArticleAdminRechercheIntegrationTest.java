package com.echomigrant;

import com.echomigrant.security.SessionCookie;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** Liste des articles du dashboard paginée côté serveur, et compteurs des vues (pastille du menu). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ArticleAdminRechercheIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void filtres_statut_mesArticles_recherche_etPagination() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        String redacteur = compteAvecRole(admin, "redacteur");
        String mot = "quokka" + UUID.randomUUID().toString().substring(0, 6);
        creerArticle(redacteur, "Brouillon " + mot + " un");
        creerArticle(redacteur, "Brouillon " + mot + " deux");
        Long aPublier = creerArticle(redacteur, "Publié " + mot);
        mockMvc.perform(patch("/api/articles/" + aPublier + "/statut").header("Authorization", "Bearer " + redacteur)
            .contentType("application/json").content("{\"statut\": \"publie\"}")).andExpect(status().isOk());

        mockMvc.perform(get("/api/articles/admin/recherche").param("q", mot).param("statut", "brouillon")
                .param("taille", "1").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.contenu.length()").value(1));

        // « Mes articles » : l'admin n'en a aucun avec ce mot, le rédacteur en a 3
        mockMvc.perform(get("/api/articles/admin/recherche").param("q", mot).param("auteur", "moi")
                .header("Authorization", "Bearer " + admin))
            .andExpect(jsonPath("$.totalElements").value(0));
        mockMvc.perform(get("/api/articles/admin/recherche").param("q", mot).param("auteur", "moi")
                .header("Authorization", "Bearer " + redacteur))
            .andExpect(jsonPath("$.totalElements").value(3));

        mockMvc.perform(get("/api/articles/admin/recherche").param("taille", "500").header("Authorization", "Bearer " + admin))
            .andExpect(status().isBadRequest());
    }

    @Test
    void compteurs_brouillonsAFinir_selonLeRole() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        String redacteur = compteAvecRole(admin, "redacteur");
        creerArticle(redacteur, "Brouillon à finir");
        creerArticle(redacteur, "Autre brouillon à finir");

        JsonNode pourLeRedacteur = compteurs(redacteur);
        assertThat(pourLeRedacteur.get("moi").asLong()).isEqualTo(2);
        assertThat(pourLeRedacteur.get("brouillonsAFinir").asLong()).isEqualTo(2);   // les siens seulement

        JsonNode pourLAdmin = compteurs(admin);
        assertThat(pourLAdmin.get("brouillonsAFinir").asLong()).isEqualTo(pourLAdmin.get("brouillon").asLong());
        assertThat(pourLAdmin.get("tous").asLong()).isGreaterThanOrEqualTo(
            pourLAdmin.get("publie").asLong() + pourLAdmin.get("brouillon").asLong() + pourLAdmin.get("archive").asLong());

        String lecteur = compteAvecRole(admin, "lecteur");
        mockMvc.perform(get("/api/articles/admin/compteurs").header("Authorization", "Bearer " + lecteur))
            .andExpect(status().isForbidden());
    }

    // ---- utilitaires ----

    private JsonNode compteurs(String jeton) throws Exception {
        return objectMapper.readTree(mockMvc.perform(get("/api/articles/admin/compteurs").header("Authorization", "Bearer " + jeton))
            .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private Long creerArticle(String jeton, String titre) throws Exception {
        MockMultipartFile data = new MockMultipartFile("data", "", "application/json",
            objectMapper.writeValueAsBytes(Map.of("titre", titre, "resume", "Résumé", "contenu", "Contenu")));
        String body = mockMvc.perform(multipart("/api/articles").file(data).header("Authorization", "Bearer " + jeton))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return objectMapper.readTree(body).get("id").asLong();
    }

    private String compteAvecRole(String jetonAdmin, String role) throws Exception {
        String email = "recherche." + UUID.randomUUID().toString().substring(0, 8) + "@test.local";
        String body = mockMvc.perform(post("/api/auth/register").contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("nom", "Test", "prenom", role, "email", email, "password", "motdepasse123"))))
            .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        long id = objectMapper.readTree(body).get("user").get("id").asLong();
        mockMvc.perform(put("/api/utilisateurs/" + id + "/roles").header("Authorization", "Bearer " + jetonAdmin)
                .contentType("application/json").content(objectMapper.writeValueAsString(Map.of("roles", List.of(role)))))
            .andExpect(status().isOk());
        return connecter(email, "motdepasse123");
    }

    private String connecter(String email, String motDePasse) throws Exception {
        return mockMvc.perform(post("/api/auth/login").contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", motDePasse))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getCookie(SessionCookie.NOM).getValue();
    }
}
