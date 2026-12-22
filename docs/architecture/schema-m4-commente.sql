-- Copie pédagogique de la migration M4. Ne pas exécuter en plus de Flyway.

-- Fiche et état courant du véhicule.
CREATE TABLE fleet_vehicle (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    registration VARCHAR(20) NOT NULL UNIQUE,
    make VARCHAR(80) NOT NULL,
    model VARCHAR(80) NOT NULL,
    manufacture_year INTEGER NOT NULL CHECK (manufacture_year BETWEEN 1950 AND 2100),
    license_category VARCHAR(20) NOT NULL,
    gearbox VARCHAR(16) NOT NULL CHECK (gearbox IN ('MANUAL','AUTOMATIC')),
    fuel_type VARCHAR(20) NOT NULL CHECK (fuel_type IN ('GASOLINE','DIESEL','ELECTRIC','HYBRID')),
    tank_capacity_liters NUMERIC(8,2) NOT NULL CHECK (tank_capacity_liters > 0),
    odometer_km INTEGER NOT NULL CHECK (odometer_km >= 0),
    maintenance_interval_km INTEGER NOT NULL CHECK (maintenance_interval_km > 0),
    next_maintenance_at_km INTEGER NOT NULL CHECK (next_maintenance_at_km >= 0),
    status VARCHAR(24) NOT NULL CHECK (status IN ('AVAILABLE','IN_MAINTENANCE','OUT_OF_SERVICE','RETIRED')),
    insurance_valid_from DATE NOT NULL,
    insurance_valid_until DATE NOT NULL,
    inspection_valid_until DATE NOT NULL,
    inspection_passed BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Historique des relevés manuels ou de séance.
CREATE TABLE fleet_vehicle_reading (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    recorded_at TIMESTAMPTZ NOT NULL,
    odometer_km INTEGER NOT NULL CHECK (odometer_km >= 0),
    fuel_liters NUMERIC(8,2) NOT NULL CHECK (fuel_liters >= 0),
    source VARCHAR(16) NOT NULL CHECK (source IN ('MANUAL','LESSON')),
    lesson_reference UUID UNIQUE,
    note VARCHAR(500)
);
CREATE INDEX ix_fleet_reading_vehicle_time ON fleet_vehicle_reading(vehicle_id,recorded_at DESC);

-- Incidents, gravité et dates de prise en charge et de résolution.
CREATE TABLE fleet_incident (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    description VARCHAR(2000) NOT NULL,
    severity VARCHAR(16) NOT NULL DEFAULT 'MEDIUM' CHECK (severity IN ('LOW','MEDIUM','HIGH')),
    claimed_at TIMESTAMPTZ,
    reported_at TIMESTAMPTZ NOT NULL,
    resolved_at TIMESTAMPTZ,
    reported_by UUID,
    lesson_reference UUID,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    CHECK (resolved_at IS NULL OR resolved_at >= reported_at)
);
CREATE INDEX ix_fleet_incident_open ON fleet_incident(vehicle_id) WHERE resolved_at IS NULL;

-- Échéances d'entretien par date ou kilométrage.
CREATE TABLE fleet_maintenance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    due_date DATE,
    due_odometer_km INTEGER CHECK (due_odometer_km IS NULL OR due_odometer_km >= 0),
    description VARCHAR(1000) NOT NULL,
    completed_at TIMESTAMPTZ,
    completed_odometer_km INTEGER,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (due_date IS NOT NULL OR due_odometer_km IS NOT NULL)
);

-- Réparations et éventuel lien vers un incident.
CREATE TABLE fleet_repair (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    incident_id UUID REFERENCES fleet_incident(id),
    description VARCHAR(1200) NOT NULL,
    opened_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    closed_at TIMESTAMPTZ,
    cost_amount NUMERIC(10,2) CHECK (cost_amount IS NULL OR cost_amount >= 0)
);

-- Périodes de couverture et références des polices.
CREATE TABLE fleet_insurance (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    insurer VARCHAR(120) NOT NULL,
    policy_number VARCHAR(100) NOT NULL,
    valid_from DATE NOT NULL,
    valid_until DATE NOT NULL,
    document_key VARCHAR(500),
    CHECK (valid_until >= valid_from)
);

-- Résultats et dates de validité des contrôles.
CREATE TABLE fleet_technical_inspection (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    inspected_at DATE NOT NULL,
    valid_until DATE NOT NULL,
    result VARCHAR(20) NOT NULL CHECK (result IN ('PASSED','FAILED','CONDITIONAL')),
    document_key VARCHAR(500),
    CHECK (valid_until >= inspected_at)
);

-- Références des photos stockées pour les véhicules et incidents.
CREATE TABLE fleet_vehicle_photo (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    vehicle_id UUID NOT NULL REFERENCES fleet_vehicle(id),
    incident_id UUID REFERENCES fleet_incident(id),
    storage_key VARCHAR(500) NOT NULL,
    content_type VARCHAR(80) NOT NULL CHECK (content_type IN ('image/jpeg','image/png','image/webp')),
    uploaded_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Événements de flotte en attente de publication et dates de reprise.
CREATE TABLE fleet_outbox (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    payload TEXT NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL UNIQUE
);
CREATE INDEX ix_fleet_outbox_due ON fleet_outbox(next_attempt_at) WHERE published_at IS NULL;

-- Historique visible dans le centre de notifications.
CREATE TABLE notification (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    recipient_id UUID NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    title VARCHAR(160) NOT NULL,
    body VARCHAR(2000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMPTZ,
    idempotency_key VARCHAR(160) NOT NULL UNIQUE
);
CREATE INDEX ix_notification_inbox ON notification(recipient_id,created_at DESC);

-- Préférences générales par utilisateur et canal.
CREATE TABLE notification_preference (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    channel VARCHAR(16) NOT NULL CHECK (channel IN ('PUSH','EMAIL')),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(user_id,channel)
);

-- État et prochaine échéance de chaque tentative de livraison.
CREATE TABLE notification_delivery_attempt (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    notification_id UUID NOT NULL REFERENCES notification(id),
    channel VARCHAR(16) NOT NULL CHECK (channel IN ('PUSH','EMAIL')),
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','DELIVERED','FAILED')),
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_error VARCHAR(1000),
    delivered_at TIMESTAMPTZ,
    UNIQUE(notification_id,channel)
);
CREATE INDEX ix_notification_delivery_due ON notification_delivery_attempt(next_attempt_at) WHERE status='PENDING';

-- Rappels planifiés par leçon, destinataire et version.
CREATE TABLE lesson_reminder (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    lesson_id UUID NOT NULL,
    recipient_id UUID NOT NULL,
    lesson_starts_at TIMESTAMPTZ NOT NULL,
    offset_hours INTEGER NOT NULL CHECK (offset_hours IN (1,8)),
    generation BIGINT NOT NULL,
    scheduled_at TIMESTAMPTZ NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING','SENT','CANCELLED')),
    UNIQUE(lesson_id,recipient_id,offset_hours,generation)
);
CREATE INDEX ix_lesson_reminder_due ON lesson_reminder(scheduled_at) WHERE status='PENDING';

-- Projection JSON de données d'activité.
CREATE TABLE activity_projection (
    projection_key VARCHAR(100) PRIMARY KEY,
    generated_at TIMESTAMPTZ NOT NULL,
    payload JSONB NOT NULL
);

-- Messages rattachés à un dossier ou une leçon.
CREATE TABLE communication_message (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sender_id UUID NOT NULL,
    recipient_id UUID NOT NULL,
    context_type VARCHAR(20) NOT NULL CHECK (context_type IN ('DOSSIER','LESSON')),
    context_id UUID NOT NULL,
    body VARCHAR(3000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMPTZ,
    idempotency_key VARCHAR(160) NOT NULL UNIQUE
);
CREATE INDEX ix_message_recipient_created ON communication_message(recipient_id,created_at DESC);

-- Notes et commentaires des utilisateurs.
CREATE TABLE communication_feedback (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    author_id UUID NOT NULL,
    target_id UUID NOT NULL,
    lesson_reference UUID,
    rating INTEGER NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment VARCHAR(2000),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Alertes et suivi de leur traitement.
CREATE TABLE communication_alert (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    creator_id UUID NOT NULL,
    latitude DOUBLE PRECISION,
    longitude DOUBLE PRECISION,
    alert_type VARCHAR(24) NOT NULL CHECK (alert_type IN ('EMERGENCY','APPROACH','FLEET')),
    lesson_reference UUID,
    details VARCHAR(1200) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','ACKNOWLEDGED','RESOLVED')),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMPTZ
);

-- Préférences par type d'événement et canal.
CREATE TABLE notification_type_preference (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    channel VARCHAR(16) NOT NULL CHECK (channel IN ('PUSH','EMAIL')),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    UNIQUE(user_id,event_type,channel)
);
