-- Jetons de rafraîchissement : prolongent la session sans redemander le mot de passe, alors que le
-- jeton d'accès (JWT) ne dure que 15 minutes. Le jeton lui-même n'est jamais stocké, seulement son
-- empreinte SHA-256 : une copie de la base ne permet pas de se connecter.
-- Rotation : chaque utilisation remplace le jeton (revoque_le renseigné, remplace_par = empreinte du
-- nouveau) ; réutiliser un jeton déjà remplacé révèle un vol et ferme toutes les sessions de l'utilisateur.
CREATE TABLE jetons_rafraichissement (
    id BIGSERIAL PRIMARY KEY,
    utilisateur_id BIGINT NOT NULL REFERENCES utilisateurs(id) ON DELETE CASCADE,
    empreinte VARCHAR(64) NOT NULL UNIQUE,
    expire_le TIMESTAMP NOT NULL,
    cree_le TIMESTAMP NOT NULL DEFAULT now(),
    revoque_le TIMESTAMP,
    remplace_par VARCHAR(64)
);

CREATE INDEX idx_jetons_rafraichissement_utilisateur ON jetons_rafraichissement(utilisateur_id);
