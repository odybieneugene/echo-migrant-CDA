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

/** Mot de passe choisi à l'inscription : 12 caractères minimum, 72 octets maximum (limite de BCrypt). */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MotDePasseRobusteIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void onzeCaracteres_refuse400() throws Exception {
        inscrire("mdp.court@example.com", "abcdefghijk")
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.password").value("Le mot de passe doit contenir au moins 12 caractères"));
    }

    @Test
    void douzeCaracteres_accepte() throws Exception {
        inscrire("mdp.douze@example.com", "abcdefghijkl")
            .andExpect(status().isCreated());
    }

    @Test
    void lesAccentsComptentPourUnCaractere() throws Exception {
        // 12 caractères, mais 18 octets en UTF-8 : c'est le nombre de caractères qui compte
        inscrire("mdp.accents@example.com", "éééééééééééé")
            .andExpect(status().isCreated());
    }

    @Test
    void plusDe72Octets_refuse400_etPas500() throws Exception {
        // 40 caractères accentués = 80 octets : BCrypt refuserait de le hacher (avant : erreur 500)
        inscrire("mdp.long@example.com", "é".repeat(40))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.fieldErrors.password").value("Le mot de passe est trop long (72 octets maximum)"));
    }

    private ResultActions inscrire(String email, String motDePasse) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of(
                "nom", "Test", "prenom", "Mdp", "email", email, "password", motDePasse))));
    }
}
