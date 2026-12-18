-- M1 : registre des heures liées aux leçons (contrat PackageLedger, docs/api/planning-core.md).
-- Corrige la migration V20261217160000_1 sans la modifier.

-- La dérogation de solde accordée à la retenue est conservée avec elle :
-- elle couvre le règlement du volume déjà autorisé, pas un dépassement supplémentaire.
ALTER TABLE package_ledger_entries
    ADD COLUMN authorized_overdraft boolean NOT NULL DEFAULT false;

-- Un mouvement de leçon porte toujours la leçon et la commande (idempotence par command_id UNIQUE).
ALTER TABLE package_ledger_entries
    ADD CONSTRAINT package_ledger_lesson_moves
    CHECK (entry_type NOT IN ('HOLD', 'RELEASE', 'SETTLE')
           OR (lesson_id IS NOT NULL AND command_id IS NOT NULL));

-- Une seule retenue par leçon.
CREATE UNIQUE INDEX package_ledger_one_hold_per_lesson
    ON package_ledger_entries (lesson_id) WHERE entry_type = 'HOLD';

-- Une seule clôture par leçon : libération OU règlement, jamais les deux, jamais deux fois.
CREATE UNIQUE INDEX package_ledger_one_closure_per_lesson
    ON package_ledger_entries (lesson_id) WHERE entry_type IN ('RELEASE', 'SETTLE');
