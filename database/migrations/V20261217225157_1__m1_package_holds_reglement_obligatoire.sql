-- M1 : corrige la contrainte package_holds_closure_consistent (V20261217224812_1).
-- En SQL, « settled_minutes >= 0 » vaut NULL quand settled_minutes est NULL, et un CHECK accepte
-- NULL : une retenue SETTLED sans minutes facturées passait. On exige la valeur explicitement.
ALTER TABLE package_holds DROP CONSTRAINT package_holds_closure_consistent;
ALTER TABLE package_holds
    ADD CONSTRAINT package_holds_closure_consistent CHECK (
        (status = 'HELD' AND closed_at IS NULL AND settled_minutes IS NULL)
        OR (status = 'RELEASED' AND closed_at IS NOT NULL AND settled_minutes IS NULL)
        OR (status = 'SETTLED' AND closed_at IS NOT NULL
            AND settled_minutes IS NOT NULL AND settled_minutes >= 0));
