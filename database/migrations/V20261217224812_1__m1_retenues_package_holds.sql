-- M1 : les retenues de leçons utilisent la table prévue package_holds (V20261217160000_1).
-- L'étape précédente (V20261217223054_1) les déduisait du registre et y avait ajouté une colonne
-- de dérogation : package_holds devient l'état de la retenue, le registre garde l'historique.

-- 1. Reprise des retenues déjà écrites dans le registre (aucune perte en cas de données).
INSERT INTO package_holds (lesson_id, student_package_id, held_minutes, overdraft_authorized,
                           status, settled_minutes, created_at, closed_at)
SELECT h.lesson_id,
       h.student_package_id,
       -h.minutes_delta,
       h.authorized_overdraft,
       CASE c.entry_type WHEN 'RELEASE' THEN 'RELEASED' WHEN 'SETTLE' THEN 'SETTLED' ELSE 'HELD' END,
       CASE WHEN c.entry_type = 'SETTLE' THEN -h.minutes_delta - c.minutes_delta END,
       h.created_at,
       c.created_at
FROM package_ledger_entries h
LEFT JOIN package_ledger_entries c
       ON c.lesson_id = h.lesson_id AND c.entry_type IN ('RELEASE', 'SETTLE')
WHERE h.entry_type = 'HOLD'
ON CONFLICT (lesson_id) DO NOTHING;

-- 2. La dérogation est portée par package_holds.overdraft_authorized : colonne redondante retirée.
ALTER TABLE package_ledger_entries DROP COLUMN authorized_overdraft;

-- 3. Cohérence d'une retenue : ouverte sans date de clôture, close avec ; débit seulement si réglée.
ALTER TABLE package_holds
    ADD CONSTRAINT package_holds_closure_consistent CHECK (
        (status = 'HELD' AND closed_at IS NULL AND settled_minutes IS NULL)
        OR (status = 'RELEASED' AND closed_at IS NOT NULL AND settled_minutes IS NULL)
        OR (status = 'SETTLED' AND closed_at IS NOT NULL AND settled_minutes >= 0));

CREATE INDEX package_holds_by_package ON package_holds (student_package_id) WHERE status = 'HELD';
