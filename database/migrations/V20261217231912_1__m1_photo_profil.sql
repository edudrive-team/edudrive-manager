-- M1 : photo de profil. Comme les pièces, le contenu est dans le stockage de fichiers ;
-- ici seulement la clé opaque (jamais une URL), le type et la date de mise à jour.
ALTER TABLE users
    ADD COLUMN photo_key          varchar(64) UNIQUE,
    ADD COLUMN photo_content_type varchar(20) CHECK (photo_content_type IN ('image/jpeg', 'image/png')),
    ADD COLUMN photo_updated_at   timestamptz,
    ADD CONSTRAINT users_photo_complete CHECK (
        (photo_key IS NULL AND photo_content_type IS NULL AND photo_updated_at IS NULL)
        OR (photo_key IS NOT NULL AND photo_content_type IS NOT NULL AND photo_updated_at IS NOT NULL));
