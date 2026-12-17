-- M1 : configuration de l'auto-école (cahier §3.4.2). Une seule ligne (id = 1).
-- Les règles de réservation de M2 (préavis, annulation) restent dans sa configuration.
CREATE TABLE school_settings (
    id                          smallint     PRIMARY KEY DEFAULT 1 CHECK (id = 1),
    name                        varchar(150) NOT NULL,
    address                     varchar(255),
    phone                       varchar(20),
    email                       varchar(255),
    -- {"MONDAY":[{"opens":"08:00","closes":"12:00"},...], ...} ; jour absent = fermé.
    opening_hours               jsonb        NOT NULL,
    -- ["NATIONAL_ID","ID_PHOTO",...] : pièces exigées pour un dossier complet.
    required_documents          jsonb        NOT NULL,
    low_balance_minutes         integer      NOT NULL CHECK (low_balance_minutes BETWEEN 0 AND 6000),
    expiring_within_days        integer      NOT NULL CHECK (expiring_within_days BETWEEN 0 AND 365),
    updated_at                  timestamptz  NOT NULL DEFAULT now(),
    updated_by                  uuid         REFERENCES users(id) ON DELETE SET NULL,
    version                     bigint       NOT NULL DEFAULT 0
);

-- Valeurs de départ, modifiables par l'administrateur (seuils repris de l'étape forfaits).
INSERT INTO school_settings (id, name, opening_hours, required_documents,
                             low_balance_minutes, expiring_within_days)
VALUES (1, 'Auto-école EduDrive',
        '{"MONDAY":[{"opens":"08:00","closes":"19:00"}],
          "TUESDAY":[{"opens":"08:00","closes":"19:00"}],
          "WEDNESDAY":[{"opens":"08:00","closes":"19:00"}],
          "THURSDAY":[{"opens":"08:00","closes":"19:00"}],
          "FRIDAY":[{"opens":"08:00","closes":"19:00"}],
          "SATURDAY":[{"opens":"08:00","closes":"13:00"}]}',
        '["NATIONAL_ID","ID_PHOTO","MEDICAL_CERTIFICATE","PROOF_OF_ADDRESS"]',
        120, 14);
