package com.echomigrant;

import com.echomigrant.service.EnvoiEmailService;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lecture des emails simulés pendant les tests (pas de serveur SMTP : EnvoiEmailService les garde en mémoire).
 */
final class EmailsDeTest {

    private static final Pattern JETON = Pattern.compile("jeton=([A-Za-z0-9_-]+)");

    private EmailsDeTest() {
    }

    /** Dernier email reçu par cette adresse, s'il y en a un. */
    static Optional<EnvoiEmailService.Email> dernier(EnvoiEmailService emails, String destinataire) {
        List<EnvoiEmailService.Email> tous = emails.derniersEmails();
        for (int i = tous.size() - 1; i >= 0; i--) {
            if (tous.get(i).destinataire().equalsIgnoreCase(destinataire)) {
                return Optional.of(tous.get(i));
            }
        }
        return Optional.empty();
    }

    /** Jeton du lien contenu dans le dernier email reçu par cette adresse. */
    static String jetonDuDernier(EnvoiEmailService emails, String destinataire) {
        String texte = dernier(emails, destinataire)
            .orElseThrow(() -> new AssertionError("Aucun email reçu par " + destinataire)).texte();
        Matcher m = JETON.matcher(texte);
        if (!m.find()) {
            throw new AssertionError("Pas de lien dans l'email : " + texte);
        }
        return m.group(1);
    }
}
