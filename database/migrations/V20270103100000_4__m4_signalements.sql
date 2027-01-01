-- Les signalements d'élèves suivent le même cycle que les autres alertes.
ALTER TABLE communication_alert DROP CONSTRAINT communication_alert_alert_type_check;
ALTER TABLE communication_alert ADD CONSTRAINT communication_alert_alert_type_check
    CHECK (alert_type IN ('EMERGENCY', 'APPROACH', 'FLEET', 'REPORT'));
