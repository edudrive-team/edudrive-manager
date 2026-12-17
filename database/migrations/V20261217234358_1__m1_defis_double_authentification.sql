-- M1 : défi de second facteur de l'administrateur (cahier §3.4.1).
-- Après un mot de passe correct, l'admin reçoit un jeton d'étape (5 min, usage unique) au lieu
-- d'une session. Seule son empreinte SHA-256 est stockée.
CREATE TABLE mfa_challenges (
    id         uuid        PRIMARY KEY,
    user_id    uuid        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash char(64)    NOT NULL UNIQUE,
    purpose    varchar(20) NOT NULL CHECK (purpose IN ('VERIFY', 'ENROLL')),
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    used_at    timestamptz,
    CHECK (expires_at > created_at)
);

CREATE INDEX mfa_challenges_by_user ON mfa_challenges (user_id);
