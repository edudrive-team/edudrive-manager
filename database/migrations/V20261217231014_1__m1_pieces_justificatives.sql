-- M1 : pièces justificatives du dossier élève (cahier §3.3.1).
-- Le contenu est dans le stockage de fichiers (port FileStorage) ; ici, seulement la référence
-- opaque, l'empreinte et le suivi. Le statut EXPIRED est calculé à la lecture (date dépassée).
CREATE TABLE student_documents (
    id               uuid         PRIMARY KEY,
    student_id       uuid         NOT NULL REFERENCES users(id),
    document_type    varchar(30)  NOT NULL
        CHECK (document_type IN ('NATIONAL_ID','ID_PHOTO','MEDICAL_CERTIFICATE','PROOF_OF_ADDRESS','OTHER')),
    status           varchar(20)  NOT NULL DEFAULT 'PENDING'
        CHECK (status IN ('PENDING','VALIDATED','REJECTED')),
    expires_on       date,
    storage_key      varchar(64)  NOT NULL UNIQUE,
    original_name    varchar(255) NOT NULL,
    content_type     varchar(50)  NOT NULL CHECK (content_type IN ('application/pdf','image/jpeg','image/png')),
    size_bytes       bigint       NOT NULL CHECK (size_bytes > 0),
    sha256           char(64)     NOT NULL,
    uploaded_by      uuid         REFERENCES users(id) ON DELETE SET NULL,
    uploaded_at      timestamptz  NOT NULL DEFAULT now(),
    reviewed_by      uuid         REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at      timestamptz,
    rejection_reason varchar(255),
    version          bigint       NOT NULL DEFAULT 0,
    -- Seul le certificat médical porte une date d'expiration.
    CHECK (expires_on IS NULL OR document_type = 'MEDICAL_CERTIFICATE'),
    -- Un refus est toujours motivé ; une pièce en attente n'a pas encore de relecture.
    CHECK (status <> 'REJECTED' OR rejection_reason IS NOT NULL),
    CHECK (status = 'PENDING' OR (reviewed_by IS NOT NULL OR reviewed_at IS NOT NULL))
);
CREATE INDEX student_documents_by_student ON student_documents (student_id, document_type, uploaded_at DESC);
