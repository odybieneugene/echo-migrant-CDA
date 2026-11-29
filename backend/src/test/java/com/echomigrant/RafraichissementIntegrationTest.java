package com.echomigrant;

import com.echomigrant.repository.JetonRafraichissementRepository;
import com.echomigrant.repository.UtilisateurRepository;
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
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Jeton d'accès court (15 min) + jeton de rafraîchissement (cookie HttpOnly limité à /api/auth),
 * remplacé à chaque utilisation (rotation).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class RafraichissementIntegrationTest {

    private static final String MOT_DE_PASSE = "motdepasse123";

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JetonRafraichissementRepository jetonRepository;
    @Autowired private UtilisateurRepository utilisateurRepository;

    @Test
    void laConnexionPoseLesDeuxCookies_leRafraichissementLimiteAApiAuth() throws Exception {
        MockHttpServletResponse reponse = inscrire("refresh.cookies@example.com");

        List<String> setCookies = reponse.getHeaders("Set-Cookie");
        String rafraichissement = setCookies.stream()
            .filter(c -> c.startsWith(SessionCookie.NOM_RAFRAICHISSEMENT + "=")).findFirst().orElseThrow();
        assertThat(rafraichissement).contains("HttpOnly", "Secure", "SameSite=Strict", "Path=/api/auth");
        assertThat(reponse.getContentAsString())
            .doesNotContain(reponse.getCookie(SessionCookie.NOM_RAFRAICHISSEMENT).getValue());
        // le jeton n'est pas stocké tel quel en base : seulement son empreinte
        assertThat(jetonRepository.findAll())
            .noneMatch(j -> j.getEmpreinte().equals(reponse.getCookie(SessionCookie.NOM_RAFRAICHISSEMENT).getValue()));
    }

    @Test
    void rafraichir_donneDeNouveauxJetons_etLeNouvelAccesFonctionne() throws Exception {
        Cookie ancien = inscrire("refresh.rotation@example.com").getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        MockHttpServletResponse reponse = rafraichir(ancien)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value("refresh.rotation@example.com"))
            .andExpect(jsonPath("$.expirationAcces").isNumber())
            .andReturn().getResponse();

        Cookie nouveau = reponse.getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);
        assertThat(nouveau.getValue()).isNotEqualTo(ancien.getValue());
        mockMvc.perform(get("/api/auth/me").cookie(reponse.getCookie(SessionCookie.NOM)))
            .andExpect(status().isOk());
        rafraichir(nouveau).andExpect(status().isOk());
    }

    /** Deux onglets rafraîchissent en même temps avec le même jeton : pas d'alarme de vol. */
    @Test
    void ancienJetonJusteRemplace_accesSeulement_sansFermerLaSession() throws Exception {
        Cookie ancien = inscrire("refresh.onglets@example.com").getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);
        Cookie nouveau = rafraichir(ancien).andReturn().getResponse().getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        MockHttpServletResponse second = rafraichir(ancien).andExpect(status().isOk()).andReturn().getResponse();
        assertThat(second.getCookie(SessionCookie.NOM)).isNotNull();
        assertThat(second.getCookie(SessionCookie.NOM_RAFRAICHISSEMENT)).isNull(); // le navigateur garde le nouveau

        rafraichir(nouveau).andExpect(status().isOk()); // la session continue
    }

    @Test
    void sansEnTeteAntiCsrf_refuse() throws Exception {
        Cookie jeton = inscrire("refresh.csrf@example.com").getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        mockMvc.perform(post("/api/auth/refresh").cookie(jeton))
            .andExpect(status().isUnauthorized());
        rafraichir(jeton).andExpect(status().isOk()); // le jeton n'a pas été consommé
    }

    @Test
    void sansCookieOuJetonInconnu_401_etCookiesEffaces() throws Exception {
        mockMvc.perform(post("/api/auth/refresh").header("X-Requested-With", "XMLHttpRequest"))
            .andExpect(status().isUnauthorized());

        rafraichir(new Cookie(SessionCookie.NOM_RAFRAICHISSEMENT, "jeton-invente"))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").value("Session expirée. Veuillez vous reconnecter."))
            .andExpect(cookie().maxAge(SessionCookie.NOM_RAFRAICHISSEMENT, 0))
            .andExpect(cookie().maxAge(SessionCookie.NOM, 0));
    }

    @Test
    void apresDeconnexion_leJetonDeRafraichissementNeSertPlus() throws Exception {
        Cookie jeton = inscrire("refresh.logout@example.com").getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        mockMvc.perform(post("/api/auth/logout").cookie(jeton))
            .andExpect(status().isNoContent())
            .andExpect(cookie().maxAge(SessionCookie.NOM_RAFRAICHISSEMENT, 0));

        rafraichir(jeton).andExpect(status().isUnauthorized());
    }

    @Test
    void sessionExpiree_401() throws Exception {
        Cookie jeton = inscrire("refresh.expire@example.com").getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);
        Long id = utilisateurRepository.findByEmail("refresh.expire@example.com").orElseThrow().getId();
        jetonRepository.findAll().stream()
            .filter(j -> j.getUtilisateur().getId().equals(id))
            .forEach(j -> {
                j.setExpireLe(LocalDateTime.now().minusMinutes(1));
                jetonRepository.save(j);
            });

        rafraichir(jeton).andExpect(status().isUnauthorized());
    }

    /** Changer son mot de passe déconnecte les autres appareils ; l'appareil utilisé reste connecté. */
    @Test
    void changementDeMotDePasse_fermeLesAutresSessions() throws Exception {
        String email = "refresh.mdp@example.com";
        MockHttpServletResponse appareilA = inscrire(email);
        Cookie rafraichissementB = connexion(email).getCookie(SessionCookie.NOM_RAFRAICHISSEMENT);

        MockHttpServletResponse changement = mockMvc.perform(put("/api/auth/password")
                .cookie(appareilA.getCookie(SessionCookie.NOM))
                .header("X-Requested-With", "XMLHttpRequest")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "motDePasseActuel", MOT_DE_PASSE, "nouveauMotDePasse", "nouveau-mot-de-passe-2026"))))
            .andExpect(status().isNoContent())
            .andReturn().getResponse();

        rafraichir(rafraichissementB).andExpect(status().isUnauthorized());
        rafraichir(appareilA.getCookie(SessionCookie.NOM_RAFRAICHISSEMENT)).andExpect(status().isUnauthorized());
        rafraichir(changement.getCookie(SessionCookie.NOM_RAFRAICHISSEMENT)).andExpect(status().isOk());
    }

    private ResultActions rafraichir(Cookie jeton) throws Exception {
        return mockMvc.perform(post("/api/auth/refresh")
            .cookie(jeton)
            .header("X-Requested-With", "XMLHttpRequest"));
    }

    private MockHttpServletResponse inscrire(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "Test", "prenom", "Refresh", "email", email, "password", MOT_DE_PASSE))))
            .andExpect(status().isCreated())
            .andReturn().getResponse();
    }

    private MockHttpServletResponse connexion(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", MOT_DE_PASSE))))
            .andExpect(status().isOk())
            .andReturn().getResponse();
    }
}
