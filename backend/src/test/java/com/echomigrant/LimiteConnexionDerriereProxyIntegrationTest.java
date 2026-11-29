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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * En production, toutes les requêtes arrivent au backend depuis nginx (même adresse). Avec
 * server.forward-headers-strategy=framework (application-prod.yml), l'adresse du client est lue
 * dans X-Forwarded-For : un client bloqué ne doit pas bloquer les autres clients du même proxy.
 */
@SpringBootTest(properties = "server.forward-headers-strategy=framework")
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LimiteConnexionDerriereProxyIntegrationTest {

    private static final String ADRESSE_NGINX = "172.18.0.5";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void unClientBloqueDerriereLeProxyNeBloquePasLesAutres() throws Exception {
        for (int i = 0; i < 20; i++) {
            connexion("cible" + i + "@example.com", "203.0.113.50").andExpect(status().isUnauthorized());
        }
        connexion("cible0@example.com", "203.0.113.50").andExpect(status().isTooManyRequests());

        // Un autre visiteur, derrière le même nginx : pas concerné
        connexion("cible0@example.com", "203.0.113.51").andExpect(status().isUnauthorized());
    }

    /** Requête telle que la transmet nginx : X-Forwarded-For = "client, proxy" (ajouté par Caddy puis nginx). */
    private ResultActions connexion(String email, String ipClient) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
            .with(requete -> { requete.setRemoteAddr(ADRESSE_NGINX); return requete; })
            .header("X-Forwarded-For", ipClient + ", 172.18.0.1")
            .contentType("application/json")
            .content(objectMapper.writeValueAsString(Map.of("email", email, "password", "mauvais-mot-de-passe"))));
    }
}
