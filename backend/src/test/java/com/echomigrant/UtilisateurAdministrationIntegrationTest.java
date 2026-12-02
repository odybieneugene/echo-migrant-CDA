package com.echomigrant;

import com.echomigrant.repository.UtilisateurRepository;
import com.echomigrant.security.SessionCookie;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Administration des comptes : l'admin attribue les rôles (l'inscription donne toujours "lecteur"),
 * avec des garde-fous pour ne jamais se retrouver sans administrateur.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class UtilisateurAdministrationIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UtilisateurRepository utilisateurRepository;

    @Test
    void admin_promeutUnLecteurJournaliste_quiAccedeAussitotAuDashboard() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        JsonNode lecteur = inscrire("futur.journaliste@example.com");
        long id = lecteur.get("user").get("id").asLong();
        String tokenLecteur = lecteur.get("token").asText();

        mockMvc.perform(get("/api/articles/admin").header("Authorization", "Bearer " + tokenLecteur))
            .andExpect(status().isForbidden());

        changerRoles(admin, id, List.of("journaliste"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.roles.length()").value(1))
            .andExpect(jsonPath("$.roles[0]").value("journaliste"));

        // Les rôles sont relus en base à chaque requête : le même token suffit
        mockMvc.perform(get("/api/articles/admin").header("Authorization", "Bearer " + tokenLecteur))
            .andExpect(status().isOk());
    }

    @Test
    void lecteur_nePeutPasChangerDeRoles_403() throws Exception {
        JsonNode lecteur = inscrire("lecteur.ambitieux@example.com");
        long id = lecteur.get("user").get("id").asLong();

        changerRoles(lecteur.get("token").asText(), id, List.of("admin"))
            .andExpect(status().isForbidden());
    }

    @Test
    void roleInconnu_400() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        long id = inscrire("role.inconnu@example.com").get("user").get("id").asLong();

        changerRoles(admin, id, List.of("superadmin"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Rôle inconnu : superadmin"));
    }

    @Test
    void listeDeRolesVide_400() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        long id = inscrire("roles.vides@example.com").get("user").get("id").asLong();

        changerRoles(admin, id, List.of())
            .andExpect(status().isBadRequest());
    }

    @Test
    void admin_nePeutPasRetirerSonPropreRoleAdmin() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        long adminId = utilisateurRepository.findByEmail("admin@echomigrant.local").orElseThrow().getId();

        changerRoles(admin, adminId, List.of("lecteur"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Vous ne pouvez pas retirer votre propre rôle administrateur"));
    }

    @Test
    void admin_nePeutPasSupprimerSonPropreCompte() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        long adminId = utilisateurRepository.findByEmail("admin@echomigrant.local").orElseThrow().getId();

        mockMvc.perform(delete("/api/utilisateurs/" + adminId).header("Authorization", "Bearer " + admin))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Vous ne pouvez pas supprimer votre propre compte"));
    }

    @Test
    void admin_supprimeUnCompte() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        long id = inscrire("a.supprimer@example.com").get("user").get("id").asLong();

        mockMvc.perform(delete("/api/utilisateurs/" + id).header("Authorization", "Bearer " + admin))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/utilisateurs/" + id).header("Authorization", "Bearer " + admin))
            .andExpect(status().isNotFound());
    }

    @Test
    void admin_creeLeCompteDUnJournaliste_quiSeConnecteSansSInscrire() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");

        creerCompte(admin, "cree.par.admin@example.com", "journaliste", "depart-mdp-2026")
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.email").value("cree.par.admin@example.com"))
            .andExpect(jsonPath("$.roles.length()").value(1))
            .andExpect(jsonPath("$.roles[0]").value("journaliste"))
            .andExpect(jsonPath("$.password").doesNotExist());

        // La personne se connecte avec le mot de passe de départ et a bien les droits de son rôle
        String journaliste = connecter("cree.par.admin@example.com", "depart-mdp-2026");
        mockMvc.perform(get("/api/articles/admin").header("Authorization", "Bearer " + journaliste))
            .andExpect(status().isOk());

        // ... puis le change elle-même
        mockMvc.perform(put("/api/auth/password")
                .header("Authorization", "Bearer " + journaliste)
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "motDePasseActuel", "depart-mdp-2026", "nouveauMotDePasse", "mon-propre-mdp-2026"))))
            .andExpect(status().isNoContent());
        connecter("cree.par.admin@example.com", "mon-propre-mdp-2026");
    }

    @Test
    void creationDeCompte_emailDejaPris_400() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        inscrire("deja.inscrit@example.com");

        creerCompte(admin, "deja.inscrit@example.com", "redacteur", "depart-mdp-2026")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Un compte existe déjà avec cet email"));
    }

    @Test
    void creationDeCompte_roleInconnuOuMotDePasseTropCourt_400() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");

        creerCompte(admin, "role.bidon@example.com", "superadmin", "depart-mdp-2026")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Rôle inconnu : superadmin"));
        creerCompte(admin, "mdp.court@example.com", "redacteur", "court")
            .andExpect(status().isBadRequest());
        org.assertj.core.api.Assertions.assertThat(utilisateurRepository.existsByEmail("role.bidon@example.com")).isFalse();
        org.assertj.core.api.Assertions.assertThat(utilisateurRepository.existsByEmail("mdp.court@example.com")).isFalse();
    }

    @Test
    void creationDeCompte_reserveeALAdmin() throws Exception {
        String journaliste = connecter(
            creerCompteEtRetournerEmail("journaliste.createur@example.com", "journaliste"), "depart-mdp-2026");

        creerCompte(journaliste, "complice@example.com", "admin", "depart-mdp-2026")
            .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/utilisateurs")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "A", "prenom", "B", "email", "anonyme@example.com", "role", "admin", "password", "depart-mdp-2026"))))
            .andExpect(status().isUnauthorized());
        org.assertj.core.api.Assertions.assertThat(utilisateurRepository.existsByEmail("complice@example.com")).isFalse();
        org.assertj.core.api.Assertions.assertThat(utilisateurRepository.existsByEmail("anonyme@example.com")).isFalse();
    }

    @Test
    void listeDesComptes_pagineeAvecRechercheEtFiltreParRole() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        String marqueur = "liste" + java.util.UUID.randomUUID().toString().substring(0, 6);
        creerCompte(admin, marqueur + ".a@example.com", "redacteur", "depart-mdp-2026").andExpect(status().isCreated());
        creerCompte(admin, marqueur + ".b@example.com", "redacteur", "depart-mdp-2026").andExpect(status().isCreated());
        creerCompte(admin, marqueur + ".c@example.com", "journaliste", "depart-mdp-2026").andExpect(status().isCreated());

        // Recherche dans l'email (sans tenir compte des majuscules), page de 2
        mockMvc.perform(get("/api/utilisateurs").param("q", marqueur.toUpperCase()).param("taille", "2")
                .header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.totalElements").value(3))
            .andExpect(jsonPath("$.totalPages").value(2))
            .andExpect(jsonPath("$.contenu.length()").value(2));

        // Filtre par rôle
        mockMvc.perform(get("/api/utilisateurs").param("q", marqueur).param("role", "redacteur")
                .header("Authorization", "Bearer " + admin))
            .andExpect(jsonPath("$.totalElements").value(2))
            .andExpect(jsonPath("$.contenu[0].roles[0]").value("redacteur"));

        // Recherche « prénom nom » (les comptes créés ici s'appellent Alex Martin)
        mockMvc.perform(get("/api/utilisateurs").param("q", "alex martin").param("taille", "100")
                .header("Authorization", "Bearer " + admin))
            .andExpect(jsonPath("$.contenu[?(@.email == '" + marqueur + ".c@example.com')]").exists());

        mockMvc.perform(get("/api/utilisateurs").param("page", "-1").header("Authorization", "Bearer " + admin))
            .andExpect(status().isBadRequest());
    }

    private String creerCompteEtRetournerEmail(String email, String role) throws Exception {
        creerCompte(connecter("admin@echomigrant.local", "ChangeMoi123!"), email, role, "depart-mdp-2026")
            .andExpect(status().isCreated());
        return email;
    }

    private org.springframework.test.web.servlet.ResultActions creerCompte(
            String token, String email, String role, String password) throws Exception {
        return mockMvc.perform(post("/api/utilisateurs")
            .header("Authorization", "Bearer " + token)
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of(
                "nom", "Martin", "prenom", "Alex", "email", email, "role", role, "password", password))));
    }

    private org.springframework.test.web.servlet.ResultActions changerRoles(String token, long id, List<String> roles) throws Exception {
        return mockMvc.perform(put("/api/utilisateurs/" + id + "/roles")
            .header("Authorization", "Bearer " + token)
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of("roles", roles))));
    }

    private JsonNode inscrire(String email) throws Exception {
        MockHttpServletResponse reponse = mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "Test", "prenom", "Utilisateur", "email", email, "password", "motdepasse123"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse();
        // corps de la réponse + jeton lu dans le cookie de session
        ObjectNode inscrit = (ObjectNode) objectMapper.readTree(reponse.getContentAsString());
        inscrit.put("token", reponse.getCookie(SessionCookie.NOM).getValue());
        return inscrit;
    }

    private String connecter(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getCookie(SessionCookie.NOM).getValue();
    }
}
