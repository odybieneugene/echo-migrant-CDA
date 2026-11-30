package com.echomigrant;

import com.echomigrant.repository.UtilisateurRepository;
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
import org.springframework.test.web.servlet.ResultActions;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Photo de profil : chacun change ou retire la sienne ("Mon compte"), l'admin celle de n'importe qui.
 * Le fichier est reconnu à son contenu, pas à son nom ; sans photo, photoUrl vaut null (avatar à initiales).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PhotoProfilIntegrationTest {

    /** Plus petit PNG valide (1 x 1 pixel). */
    private static final byte[] PNG = {
        (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0x0D, 'I', 'H', 'D', 'R',
        0, 0, 0, 1, 0, 0, 0, 1, 8, 6, 0, 0, 0, 0x1F, 0x15, (byte) 0xC4, (byte) 0x89
    };
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0, 0x10, 'J', 'F', 'I', 'F'};
    private static final Path UPLOADS = Path.of("target/test-uploads");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private UtilisateurRepository utilisateurRepository;

    @Test
    void sansPhoto_photoUrlNull() throws Exception {
        String jeton = inscrire("sans.photo@example.com");

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jeton))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoUrl").doesNotExist());
    }

    @Test
    void chacunChangePuisRetireSaPhoto_lAncienFichierEstSupprime() throws Exception {
        String jeton = inscrire("ma.photo@example.com");

        String premiere = photoUrl(envoyer("/api/compte/photo", jeton, "moi.png", PNG)
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoUrl").value(org.hamcrest.Matchers.matchesPattern(".*/uploads/avatars/[0-9a-f-]{36}\\.png"))));
        assertThat(fichier(premiere)).exists();

        // Une nouvelle photo remplace l'ancienne, qui disparaît du disque
        String seconde = photoUrl(envoyer("/api/compte/photo", jeton, "nouvelle.jpg", JPEG).andExpect(status().isOk()));
        assertThat(seconde).endsWith(".jpg");
        assertThat(fichier(premiere)).doesNotExist();
        assertThat(fichier(seconde)).exists();

        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + jeton))
            .andExpect(jsonPath("$.photoUrl").value(seconde));

        mockMvc.perform(delete("/api/compte/photo").header("Authorization", "Bearer " + jeton))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoUrl").doesNotExist());
        assertThat(fichier(seconde)).doesNotExist();
    }

    @Test
    void fichierQuiNEstPasUneImage_refuseMemeRenommeEnJpg() throws Exception {
        String jeton = inscrire("faux.jpg@example.com");
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>".getBytes(StandardCharsets.UTF_8);

        envoyer("/api/compte/photo", jeton, "photo.jpg", html)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("Format de photo non supporté. Formats acceptés : JPG, PNG, WebP"));
        envoyer("/api/compte/photo", jeton, "photo.svg", svg)
            .andExpect(status().isBadRequest());
        assertThat(utilisateurRepository.findByEmail("faux.jpg@example.com").orElseThrow().getPhoto()).isNull();
    }

    @Test
    void photoDePlusDe2Mo_refusee() throws Exception {
        String jeton = inscrire("grosse.photo@example.com");
        byte[] grosse = new byte[2 * 1024 * 1024 + 1];
        System.arraycopy(PNG, 0, grosse, 0, PNG.length);

        envoyer("/api/compte/photo", jeton, "grosse.png", grosse)
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.message").value("La photo dépasse la taille maximale autorisée (2 Mo)"));
    }

    @Test
    void lAdminChangeEtRetireLaPhotoDeQuelquUn() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        inscrire("photo.moderee@example.com");
        long id = utilisateurRepository.findByEmail("photo.moderee@example.com").orElseThrow().getId();

        String url = photoUrl(envoyer("/api/utilisateurs/" + id + "/photo", admin, "x.png", PNG).andExpect(status().isOk()));
        assertThat(fichier(url)).exists();

        mockMvc.perform(delete("/api/utilisateurs/" + id + "/photo").header("Authorization", "Bearer " + admin))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.photoUrl").doesNotExist());
        assertThat(fichier(url)).doesNotExist();
    }

    @Test
    void unNonAdminNePeutPasToucherALaPhotoDesAutres() throws Exception {
        String jeton = inscrire("curieux.photo@example.com");
        inscrire("victime.photo@example.com");
        long victime = utilisateurRepository.findByEmail("victime.photo@example.com").orElseThrow().getId();

        envoyer("/api/utilisateurs/" + victime + "/photo", jeton, "x.png", PNG).andExpect(status().isForbidden());
        mockMvc.perform(delete("/api/utilisateurs/" + victime + "/photo").header("Authorization", "Bearer " + jeton))
            .andExpect(status().isForbidden());
        // Sans être connecté : 401
        mockMvc.perform(multipart("/api/compte/photo").file(new MockMultipartFile("photo", "x.png", "image/png", PNG)))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void supprimerUnCompteSupprimeAussiSaPhoto() throws Exception {
        String admin = connecter("admin@echomigrant.local", "ChangeMoi123!");
        String jeton = inscrire("compte.supprime.photo@example.com");
        String url = photoUrl(envoyer("/api/compte/photo", jeton, "x.png", PNG).andExpect(status().isOk()));
        long id = utilisateurRepository.findByEmail("compte.supprime.photo@example.com").orElseThrow().getId();

        mockMvc.perform(delete("/api/utilisateurs/" + id).header("Authorization", "Bearer " + admin))
            .andExpect(status().isNoContent());
        assertThat(fichier(url)).doesNotExist();
    }

    private ResultActions envoyer(String route, String jeton, String nom, byte[] contenu) throws Exception {
        return mockMvc.perform(multipart(route)
            .file(new MockMultipartFile("photo", nom, "image/png", contenu))
            .header("Authorization", "Bearer " + jeton));
    }

    private String photoUrl(ResultActions resultat) throws Exception {
        JsonNode corps = objectMapper.readTree(resultat.andReturn().getResponse().getContentAsString());
        return corps.get("photoUrl").asText();
    }

    /** Fichier sur le disque correspondant à une URL ".../uploads/avatars/xxx.png". */
    private Path fichier(String url) {
        return UPLOADS.resolve(url.substring(url.indexOf("/uploads/") + "/uploads/".length()));
    }

    private String inscrire(String email) throws Exception {
        return mockMvc.perform(post("/api/auth/register")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of(
                    "nom", "Test", "prenom", "Photo", "email", email, "password", "motdepasse123"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getCookie(SessionCookie.NOM).getValue();
    }

    private String connecter(String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login")
                .contentType("application/json")
                .content(objectMapper.writeValueAsString(Map.of("email", email, "password", password))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getCookie(SessionCookie.NOM).getValue();
    }
}
