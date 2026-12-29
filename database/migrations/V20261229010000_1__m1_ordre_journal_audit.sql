-- M1 : ordre d'écriture du journal d'audit.
-- Deux traces d'une même opération peuvent porter la même date : occurred_at seul ne les ordonne
-- pas, et l'identifiant est aléatoire. Les lignes existantes sont numérotées dans leur ordre de
-- stockage.
ALTER TABLE audit_logs ADD COLUMN seq bigint GENERATED ALWAYS AS IDENTITY;
