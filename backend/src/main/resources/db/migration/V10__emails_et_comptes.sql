-- Emails liés aux comptes : vérification de l'adresse, mot de passe oublié, désinscription de la newsletter.

-- Adresse email confirmée ? Les comptes existants sont considérés comme vérifiés (créés par l'admin ou
-- avant cette règle) ; une nouvelle inscription démarre à FALSE et doit cliquer sur le lien reçu.
-- Sans email vérifié, on ne peut pas commenter (anti-spam).
ALTER TABLE utilisateurs ADD COLUMN email_verifie BOOLEAN NOT NULL DEFAULT TRUE;

-- Jetons à usage unique envoyés par email. Comme pour les sessions (V8), seule l'empreinte SHA-256
-- est stockée : une copie de la base ne permet pas de réinitialiser un mot de passe.
CREATE TABLE jetons_email (
    id BIGSERIAL PRIMARY KEY,
    utilisateur_id BIGINT NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
    type VARCHAR(20) NOT NULL CHECK (type IN ('verification', 'reinitialisation')),
    empreinte VARCHAR(64) NOT NULL UNIQUE,
    expire_le TIMESTAMP NOT NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_jetons_email_utilisateur ON jetons_email(utilisateur_id);

-- Lien de désinscription mis dans chaque email de la newsletter (sans connexion).
ALTER TABLE newsletter_inscriptions ADD COLUMN jeton_desinscription VARCHAR(64);
UPDATE newsletter_inscriptions
   SET jeton_desinscription = md5(random()::text || id::text || clock_timestamp()::text) || md5(random()::text);
ALTER TABLE newsletter_inscriptions ALTER COLUMN jeton_desinscription SET NOT NULL;
CREATE UNIQUE INDEX idx_newsletter_jeton_desinscription ON newsletter_inscriptions(jeton_desinscription);
