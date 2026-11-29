package com.echomigrant;

import com.echomigrant.security.SessionCookie;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Détection de vol : un jeton de rafraîchissement déjà remplacé, présenté à nouveau (hors du délai
 * de grâce, mis à 0 ici), ferme toutes les sessions de l'utilisateur, y compris celle du voleur.
 */
@SpringBootTest(properties = "app.auth.delai-grace-rafraichissement=0s")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ReutilisationJetonIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void reutiliserUnJetonRemplace_fermeToutesLesSessions() throws Exception {
        Cookie vole = mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "Test", "prenom", "Vol", "email", "victime.vol@example.com", "password", "motdepasse123"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        // Le voleur utilise sa copie en premier : il obtient une session...
        Cookie sessionDuVoleur = rafraichir(vole).andExpect(status().isOk())
            .andReturn().getResponse().getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        // ... puis le navigateur de la victime présente le même jeton, déjà remplacé : alarme
        rafraichir(vole).andExpect(status().isUnauthorized());

        // La session du voleur est fermée aussi
        rafraichir(sessionDuVoleur).andExpect(status().isUnauthorized());
    }

    private ResultActions rafraichir(Cookie jeton) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
            .cookie(jeton)
            .header("X-Requested-With", "XMLHttpRequest"));
    }
}
