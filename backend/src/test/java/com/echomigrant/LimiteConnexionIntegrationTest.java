package com.echomigrant;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Protection contre la force brute sur /api/auth/login (5 échecs par compte et par IP,
 * 20 par IP). Chaque test utilise ses propres adresses IP : les compteurs sont partagés
 * par tous les tests du contexte Spring.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LimiteConnexionIntegrationTest {

    private static final String BON_MOT_DE_PASSE = "motdepasse123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void apresCinqEchecs_memeLeBonMotDePasseEstRefuse429_maisPasDepuisUneAutreAdresse() throws Exception {
        inscrire("force.brute@example.com");
        for (int i = 0; i < 5; i++) {
            connexion("force.brute@example.com", "mauvais-" + i, "198.51.100.1").andExpect(status().isUnauthorized());
        }

        connexion("force.brute@example.com", BON_MOT_DE_PASSE, "198.51.100.1")
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"))
            .andExpect(jsonPath("$.message").value("Trop de tentatives de connexion. Réessayez dans 15 minute(s)."));

        // Le vrai propriétaire, ailleurs, n'est pas bloqué : un attaquant ne peut pas verrouiller son compte
        connexion("force.brute@example.com", BON_MOT_DE_PASSE, "198.51.100.2").andExpect(status().isOk());
    }

    @Test
    void uneConnexionReussieRemetLeCompteurDuCompteAZero() throws Exception {
        inscrire("etourdi@example.com");
        for (int i = 0; i < 4; i++) {
            connexion("etourdi@example.com", "faute-" + i, "198.51.100.10").andExpect(status().isUnauthorized());
        }
        connexion("etourdi@example.com", BON_MOT_DE_PASSE, "198.51.100.10").andExpect(status().isOk());

        for (int i = 0; i < 4; i++) {
            connexion("etourdi@example.com", "faute-" + i, "198.51.100.10").andExpect(status().isUnauthorized());
        }
        connexion("etourdi@example.com", BON_MOT_DE_PASSE, "198.51.100.10").andExpect(status().isOk());
    }

    @Test
    void vingtEchecsDepuisUneAdresse_toutesLesConnexionsDeCetteAdresseBloquees() throws Exception {
        inscrire("victime.pulverisation@example.com");
        // un mot de passe courant essayé sur 20 comptes différents (moins de 5 par compte)
        for (int i = 0; i < 20; i++) {
            connexion("compte" + i + "@example.com", "Motdepasse2026", "198.51.100.20").andExpect(status().isUnauthorized());
        }

        connexion("victime.pulverisation@example.com", BON_MOT_DE_PASSE, "198.51.100.20")
            .andExpect(status().isTooManyRequests());
    }

    @Test
    void unEmailInexistantEstBloqueCommeUnAutre_pasDIndiceSurLesComptesExistants() throws Exception {
        for (int i = 0; i < 5; i++) {
            connexion("personne@example.com", "essai-" + i, "198.51.100.30").andExpect(status().isUnauthorized());
        }
        connexion("personne@example.com", "essai-5", "198.51.100.30").andExpect(status().isTooManyRequests());
    }

    private void inscrire(String email) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "Test", "prenom", "Limite", "email", email, "password", BON_MOT_DE_PASSE))))
            .andExpect(status().isCreated());
    }

    private ResultActions connexion(String email, String motDePasse, String ip) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
            .with(requete -> { requete.setRemoteAddr(ip); return requete; })
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of("email", email, "password", motDePasse))));
    }
}
