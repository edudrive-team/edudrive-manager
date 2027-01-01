-- Connexion par un fournisseur d'identité tiers (cahier §3.1.1).
-- subject : identifiant stable du compte chez le fournisseur (« sub »), l'email pouvant changer.
CREATE TABLE oauth_identities (
    provider   varchar(20)  NOT NULL CHECK (provider IN ('GOOGLE')),
    subject    varchar(255) NOT NULL,
    user_id    uuid         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    created_at timestamptz  NOT NULL DEFAULT now(),
    PRIMARY KEY (provider, subject),
    UNIQUE (provider, user_id)
);
