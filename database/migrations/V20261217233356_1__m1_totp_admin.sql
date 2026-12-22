-- M1 : double authentification TOTP de l'administrateur (cahier §3.4.1).
-- users.totp_secret (V20261217160000_1) reçoit le secret chiffré (AES-256-GCM), jamais en clair.

-- Dernier pas de temps (30 s) accepté : un même code ne sert qu'une fois.
ALTER TABLE users ADD COLUMN totp_last_step bigint;

-- Codes de secours à usage unique (téléphone perdu), stockés hachés.
CREATE TABLE totp_recovery_codes (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    code_hash  char(64)    NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    used_at    timestamptz,
    UNIQUE (user_id, code_hash)
);

-- Un TOTP activé a forcément un secret.
ALTER TABLE users ADD CONSTRAINT users_totp_enabled_has_secret
    CHECK (NOT totp_enabled OR totp_secret IS NOT NULL);
