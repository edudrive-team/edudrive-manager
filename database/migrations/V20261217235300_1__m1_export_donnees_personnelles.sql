-- M1 : export des données personnelles (cahier §3.5.9).
-- Le journal d'audit est lu par personne concernée (export, limite de fréquence, anonymisation) :
-- sans cet index, chaque lecture parcourrait tout le journal.
CREATE INDEX audit_logs_by_entity ON audit_logs (entity_id, occurred_at DESC);
