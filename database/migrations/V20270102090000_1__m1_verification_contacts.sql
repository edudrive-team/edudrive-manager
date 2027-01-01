-- M1 - Vérification de l'email et du téléphone.

-- Invitation : comptes créés par l'école. Codes envoyés au nouveau contact lors d'un changement.
ALTER TABLE one_time_codes DROP CONSTRAINT one_time_codes_purpose_check;
ALTER TABLE one_time_codes ADD CONSTRAINT one_time_codes_purpose_check
    CHECK (purpose IN ('ACTIVATION', 'PASSWORD_RESET', 'INVITATION', 'EMAIL_CHANGE', 'PHONE_CHANGE'));

-- invited_at : dernière invitation envoyée. unverified : aucun contact confirmé à ce jour ; reste vrai si
-- le compte est désactivé puis réactivé sans avoir été vérifié.
ALTER TABLE users ADD COLUMN invited_at timestamptz;
ALTER TABLE users ADD COLUMN unverified boolean NOT NULL DEFAULT false;
UPDATE users SET unverified = true WHERE status = 'PENDING';

-- Nouveau contact en attente de confirmation ; users garde le contact confirmé.
CREATE TABLE contact_changes (
    user_id      uuid         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    type         varchar(10)  NOT NULL CHECK (type IN ('EMAIL', 'PHONE')),
    new_value    varchar(255) NOT NULL,
    requested_at timestamptz  NOT NULL DEFAULT now(),
    PRIMARY KEY (user_id, type)
);
