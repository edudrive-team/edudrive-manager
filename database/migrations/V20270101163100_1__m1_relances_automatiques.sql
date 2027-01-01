-- M1 : relances automatiques des élèves (cahier §3.1.5, §3.3.1, §3.3.2).
-- Jours des relances après la détection (J, J+3, J+7) ; liste vide = relances arrêtées.
ALTER TABLE school_settings
    ADD COLUMN reminder_days jsonb NOT NULL DEFAULT '[0, 3, 7]';

-- Une situation à régler, ouverte le jour J de sa détection et close quand elle est réglée.
CREATE TABLE student_reminder_cases (
    id         uuid PRIMARY KEY,
    student_id uuid         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    kind       varchar(30)  NOT NULL CHECK (kind IN ('PACKAGE_LOW_BALANCE','PACKAGE_EXHAUSTED','PACKAGE_EXPIRING',
                                                     'DOCUMENTS_MISSING','DOCUMENTS_EXPIRING')),
    subject    varchar(40)  NOT NULL,
    opened_on  date         NOT NULL,
    closed_on  date
);
-- Une seule situation ouverte de chaque sorte par élève.
CREATE UNIQUE INDEX student_reminder_cases_one_open
    ON student_reminder_cases (student_id, kind) WHERE closed_on IS NULL;

-- La clé primaire garantit une relance au plus par étape, même avec plusieurs serveurs.
CREATE TABLE student_reminders (
    case_id uuid        NOT NULL REFERENCES student_reminder_cases(id) ON DELETE CASCADE,
    step    integer     NOT NULL CHECK (step >= 0),
    channel varchar(10) NOT NULL CHECK (channel IN ('PUSH','EMAIL')),
    sent_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (case_id, step)
);
