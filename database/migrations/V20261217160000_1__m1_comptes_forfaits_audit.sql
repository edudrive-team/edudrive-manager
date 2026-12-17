-- M1 : comptes, rôles, catégories, élèves, forfaits, registre des heures et audit.
-- Identifiants UUID, compatibles avec student_id / instructor_id de M2.

CREATE TABLE license_categories (
    code   varchar(30)  PRIMARY KEY,
    label  varchar(100) NOT NULL,
    active boolean      NOT NULL DEFAULT true
);

CREATE TABLE users (
    id                    uuid PRIMARY KEY,
    email                 varchar(255),
    phone                 varchar(20),
    password_hash         varchar(100) NOT NULL,
    first_name            varchar(100) NOT NULL,
    last_name             varchar(100) NOT NULL,
    role                  varchar(20)  NOT NULL CHECK (role IN ('STUDENT','INSTRUCTOR','SECRETARY','ADMIN')),
    status                varchar(20)  NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','ACTIVE','DISABLED','LOCKED')),
    failed_login_attempts integer      NOT NULL DEFAULT 0,
    locked_until          timestamptz,
    totp_secret           varchar(255),
    totp_enabled          boolean      NOT NULL DEFAULT false,
    created_at            timestamptz  NOT NULL DEFAULT now(),
    updated_at            timestamptz  NOT NULL DEFAULT now(),
    version               bigint       NOT NULL DEFAULT 0,
    CHECK (email IS NOT NULL OR phone IS NOT NULL)
);
CREATE UNIQUE INDEX users_email_unique ON users (lower(email)) WHERE email IS NOT NULL;
CREATE UNIQUE INDEX users_phone_unique ON users (phone) WHERE phone IS NOT NULL;

CREATE TABLE refresh_tokens (
    id         uuid PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash varchar(128) NOT NULL UNIQUE,
    expires_at timestamptz  NOT NULL,
    revoked_at timestamptz,
    created_at timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE one_time_codes (
    id         uuid PRIMARY KEY,
    user_id    uuid         NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    purpose    varchar(30)  NOT NULL CHECK (purpose IN ('ACTIVATION','PASSWORD_RESET')),
    code_hash  varchar(128) NOT NULL,
    expires_at timestamptz  NOT NULL,
    used_at    timestamptz,
    attempts   integer      NOT NULL DEFAULT 0
);
CREATE INDEX one_time_codes_lookup ON one_time_codes (user_id, purpose);

CREATE TABLE student_profiles (
    user_id                uuid PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    license_category       varchar(30) NOT NULL REFERENCES license_categories(code),
    referent_instructor_id uuid REFERENCES users(id) ON DELETE SET NULL,
    registration_date      date        NOT NULL DEFAULT CURRENT_DATE,
    status                 varchar(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','SUSPENDED','COMPLETED','ARCHIVED'))
);

CREATE TABLE instructor_categories (
    instructor_id    uuid        NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    license_category varchar(30) NOT NULL REFERENCES license_categories(code),
    PRIMARY KEY (instructor_id, license_category)
);

CREATE TABLE package_offers (
    id               uuid PRIMARY KEY,
    name             varchar(150) NOT NULL,
    license_category varchar(30)  NOT NULL REFERENCES license_categories(code),
    driving_minutes  integer      NOT NULL CHECK (driving_minutes > 0),
    mock_exams       integer      NOT NULL DEFAULT 0 CHECK (mock_exams >= 0),
    validity_days    integer      NOT NULL CHECK (validity_days > 0),
    active           boolean      NOT NULL DEFAULT true
);

CREATE TABLE student_packages (
    id               uuid PRIMARY KEY,
    student_id       uuid        NOT NULL REFERENCES student_profiles(user_id),
    offer_id         uuid        NOT NULL REFERENCES package_offers(id),
    status           varchar(20) NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE','EXHAUSTED','EXPIRED','CANCELLED')),
    starts_on        date        NOT NULL,
    expires_on       date        NOT NULL CHECK (expires_on >= starts_on),
    total_minutes    integer     NOT NULL,
    held_minutes     integer     NOT NULL DEFAULT 0 CHECK (held_minutes >= 0),
    consumed_minutes integer     NOT NULL DEFAULT 0 CHECK (consumed_minutes >= 0),
    total_mock_exams integer     NOT NULL DEFAULT 0,
    used_mock_exams  integer     NOT NULL DEFAULT 0 CHECK (used_mock_exams >= 0),
    version          bigint      NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX student_packages_one_active ON student_packages (student_id) WHERE status = 'ACTIVE';

CREATE TABLE package_holds (
    lesson_id            uuid PRIMARY KEY,
    student_package_id   uuid        NOT NULL REFERENCES student_packages(id),
    held_minutes         integer     NOT NULL CHECK (held_minutes > 0),
    overdraft_authorized boolean     NOT NULL DEFAULT false,
    status               varchar(20) NOT NULL DEFAULT 'HELD' CHECK (status IN ('HELD','RELEASED','SETTLED')),
    settled_minutes      integer,
    created_at           timestamptz NOT NULL DEFAULT now(),
    closed_at            timestamptz
);

CREATE TABLE package_ledger_entries (
    id                 uuid PRIMARY KEY,
    student_package_id uuid        NOT NULL REFERENCES student_packages(id),
    entry_type         varchar(20) NOT NULL CHECK (entry_type IN ('CREDIT','HOLD','RELEASE','SETTLE','ADJUST','MOCK_EXAM')),
    minutes_delta      integer     NOT NULL DEFAULT 0,
    lesson_id          uuid,
    command_id         uuid UNIQUE,
    reason             varchar(255),
    author_id          uuid REFERENCES users(id) ON DELETE SET NULL,
    created_at         timestamptz NOT NULL DEFAULT now(),
    CHECK (entry_type <> 'ADJUST' OR reason IS NOT NULL)
);
CREATE INDEX package_ledger_by_package ON package_ledger_entries (student_package_id, created_at);

CREATE TABLE audit_logs (
    id          uuid PRIMARY KEY,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    actor_id    uuid REFERENCES users(id) ON DELETE SET NULL,
    actor_ip    varchar(45),
    module      varchar(30) NOT NULL,
    action      varchar(50) NOT NULL,
    entity_type varchar(50),
    entity_id   varchar(50),
    old_values  jsonb,
    new_values  jsonb
);
CREATE INDEX audit_logs_by_date  ON audit_logs (occurred_at DESC);
CREATE INDEX audit_logs_by_actor ON audit_logs (actor_id, occurred_at DESC);

INSERT INTO license_categories (code, label) VALUES
    ('A', 'Moto'), ('B', 'Voiture'), ('C', 'Poids lourd'), ('D', 'Transport en commun');