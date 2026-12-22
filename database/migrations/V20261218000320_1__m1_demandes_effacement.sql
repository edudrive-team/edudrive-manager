-- M1 : demandes d'effacement des données personnelles (cahier §3.5.9).
-- L'élève demande, l'admin valide (anonymisation immédiate) ou refuse avec un motif.
CREATE TABLE erasure_requests (
    id              uuid         PRIMARY KEY,
    user_id         uuid         NOT NULL REFERENCES users(id),
    status          varchar(20)  NOT NULL DEFAULT 'REQUESTED'
                    CHECK (status IN ('REQUESTED', 'COMPLETED', 'REJECTED', 'CANCELLED')),
    reason          varchar(500),
    requested_at    timestamptz  NOT NULL DEFAULT now(),
    decided_by      uuid         REFERENCES users(id),
    decided_at      timestamptz,
    decision_reason varchar(500),
    version         bigint       NOT NULL DEFAULT 0,
    -- Une décision a un auteur et une date (sauf l'annulation par l'élève) ; un refus a un motif.
    CONSTRAINT erasure_requests_decision CHECK (
        (status = 'REQUESTED' AND decided_at IS NULL)
        OR (status = 'CANCELLED' AND decided_at IS NOT NULL)
        OR (status IN ('COMPLETED', 'REJECTED') AND decided_by IS NOT NULL AND decided_at IS NOT NULL)),
    CONSTRAINT erasure_requests_rejection_reason CHECK (status <> 'REJECTED' OR decision_reason IS NOT NULL)
);

-- Une seule demande ouverte par personne.
CREATE UNIQUE INDEX erasure_requests_one_open ON erasure_requests (user_id) WHERE status = 'REQUESTED';
CREATE INDEX erasure_requests_by_status ON erasure_requests (status, requested_at);
