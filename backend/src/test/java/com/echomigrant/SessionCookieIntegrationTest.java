package com.echomigrant;

import com.echomigrant.security.SessionCookie;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Le jeton de session voyage dans un cookie HttpOnly : jamais dans le corps des réponses,
 * donc jamais lisible par le JavaScript de la page (protection contre le vol par XSS).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SessionCookieIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void laConnexionPoseUnCookieHttpOnlySecureSameSiteStrict_etNeRenvoiePasLeJeton() throws Exception {
        inscrire("cookie.attributs@example.com");

        MockHttpServletResponse reponse = mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content(identifiants("cookie.attributs@example.com")))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(jsonPath("$.user.email").value("cookie.attributs@example.com"))
            .andExpect(jsonPath("$.expiration").isNumber())
            .andReturn().getResponse();

        String setCookie = reponse.getHeader("Set-Cookie");
        assertThat(setCookie)
            .startsWith(SessionCookie.NOM + "=")
            .contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api", "Max-Age=");
        // le jeton n'apparaît nulle part dans le corps
        String jeton = reponse.getCookie(SessionCookie.NOM).getValue();
        assertThat(reponse.getContentAsString()).doesNotContain(jeton);
    }

    @Test
    void lInscriptionNeRenvoiePasNonPlusLeJeton() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(inscription("cookie.inscription@example.com")))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").doesNotExist())
            .andExpect(cookie().httpOnly(SessionCookie.NOM, true))
            .andExpect(cookie().secure(SessionCookie.NOM, true));
    }

    @Test
    void leCookieSeulSuffitPourLesLectures() throws Exception {
        Cookie session = inscrire("cookie.lecture@example.com");

        mockMvc.perform(get("/api/auth/me").cookie(session))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.email").value("cookie.lecture@example.com"));
    }

    @Test
    void sansCookieNiEnTete_routeProtegee401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void cookieFalsifie_refuse401() throws Exception {
        mockMvc.perform(get("/api/auth/me").cookie(new Cookie(SessionCookie.NOM, "faux.jeton.signature")))
            .andExpect(status().isUnauthorized());
    }

    /**
     * Protection CSRF : une requête qui modifie des données, envoyée avec le cookie mais sans
     * l'en-tête X-Requested-With (cas d'un formulaire posté depuis un autre site), est anonyme.
     */
    @Test
    void requeteModifianteAvecCookieMaisSansEnTete_traiteeCommeAnonyme() throws Exception {
        Cookie session = inscrire("cookie.csrf@example.com");
        String changement = objectMapper.writeValueAsString(Map.of(
            "motDePasseActuel", "mauvais-mot-de-passe", "nouveauMotDePasse", "nouveau123456"));

        // Sans l'en-tête : la session n'est pas reconnue -> 401
        mockMvc.perform(put("/api/auth/password").cookie(session)
                .contentType("application/json").content(changement))
            .andExpect(status().isUnauthorized());

        // Avec l'en-tête : la session est reconnue, l'erreur vient de la saisie -> 400
        mockMvc.perform(put("/api/auth/password").cookie(session)
                .header("X-Requested-With", "XMLHttpRequest")
                .contentType("application/json").content(changement))
            .andExpect(status().isBadRequest());
    }

    @Test
    void laDeconnexionEffaceLeCookie() throws Exception {
        mockMvc.perform(post("/api/auth/logout"))
            .andExpect(status().isNoContent())
            .andExpect(cookie().maxAge(SessionCookie.NOM, 0))
            .andExpect(cookie().value(SessionCookie.NOM, ""))
            .andExpect(cookie().httpOnly(SessionCookie.NOM, true));
    }

    private Cookie inscrire(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(inscription(email)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getCookie(SessionCookie.NOM);
    }

    private String inscription(String email) throws Exception {
        return objectMapper.writeValueAsString(Map.of(
            "nom", "Test", "prenom", "Cookie", "email", email, "password", "motdepasse123"));
    }

    private String identifiants(String email) throws Exception {
        return objectMapper.writeValueAsString(Map.of("email", email, "password", "motdepasse123"));
    }
}
