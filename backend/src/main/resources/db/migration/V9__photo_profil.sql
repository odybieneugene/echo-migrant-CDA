-- Photo de profil facultative : chemin relatif sous uploads/ (ex. "avatars/3f2c....webp").
-- Sans photo (NULL), le site affiche un avatar avec les initiales.
ALTER TABLE utilisateurs ADD COLUMN photo VARCHAR(255);
