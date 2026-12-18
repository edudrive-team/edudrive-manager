-- =====================================================================================
-- EduDrive Manager - données de démonstration M1 (comptes, forfaits, RGPD).
-- DÉMO UNIQUEMENT : mots de passe et secret TOTP connus. Jamais sur une base réelle.
--
-- Prérequis : base migrée par Flyway (lancer l'application une fois).
-- Exécution (le garde-fou edudrive.allow_demo doit être activé explicitement) :
--   docker exec -i -e PGOPTIONS="-c edudrive.allow_demo=on" edudrive-manager-postgres-1 \
--     psql -U edudrive -d edudrive -v ON_ERROR_STOP=1 --single-transaction < database/fixtures/m1_demo_data.sql
-- Rejouable : identifiants fixes et ON CONFLICT DO NOTHING.
--
-- Comptes (mot de passe commun : Demo2026!)
--   admin@edudrive.demo          ADMIN, TOTP activé - secret JBSWY3DPEHPK3PXP
--                                (à saisir dans Google Authenticator, ou variable Postman adminTotpSecret).
--                                Valable seulement avec la clé TOTP_ENCRYPTION_KEY par défaut (dev).
--   directeur@edudrive.demo      ADMIN, TOTP pas encore activé : montre l'activation par QR code
--   secretariat@edudrive.demo    SECRETARY
--   karim.moniteur@edudrive.demo INSTRUCTOR (B)          nadia.monitrice@edudrive.demo INSTRUCTOR (A, B)
--   salma.eleve@edudrive.demo    STUDENT B, forfait 20 h, référent Karim
--   youssef.eleve@edudrive.demo  STUDENT B, solde faible (1 h 30) : alerte LOW_BALANCE
--   ines.eleve@edudrive.demo     STUDENT A, forfait qui expire dans 7 jours : alerte EXPIRING_SOON
--   +212612345678                STUDENT B (téléphone seul), sans forfait, demande d'effacement en attente
-- =====================================================================================

DO $$
BEGIN
  IF current_setting('edudrive.allow_demo', true) IS DISTINCT FROM 'on' THEN
    RAISE EXCEPTION 'Données de démo refusées : activer edudrive.allow_demo=on (voir l''en-tête du fichier).';
  END IF;
END $$;

-- Comptes ----------------------------------------------------------------------------
INSERT INTO users (id, email, phone, password_hash, first_name, last_name, role, status, totp_secret, totp_enabled)
VALUES
  ('d1000000-0000-4000-8000-000000000001', 'admin@edudrive.demo', '+212600000001',
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Amine', 'Alaoui', 'ADMIN', 'ACTIVE',
   'v1:hkPEpF4I1MnsuoocqUlSFVZ52KFmZIex34/bGg71qYngcPEp868=', true),
  ('d1000000-0000-4000-8000-000000000002', 'directeur@edudrive.demo', NULL,
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Hassan', 'Bennani', 'ADMIN', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000003', 'secretariat@edudrive.demo', '+212600000003',
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Sofia', 'El Idrissi', 'SECRETARY', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000004', 'karim.moniteur@edudrive.demo', '+212600000004',
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Karim', 'Tazi', 'INSTRUCTOR', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000005', 'nadia.monitrice@edudrive.demo', '+212600000005',
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Nadia', 'Chraibi', 'INSTRUCTOR', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000011', 'salma.eleve@edudrive.demo', '+212611111111',
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Salma', 'Berrada', 'STUDENT', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000012', 'youssef.eleve@edudrive.demo', NULL,
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Youssef', 'Amrani', 'STUDENT', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000013', 'ines.eleve@edudrive.demo', NULL,
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Inès', 'Fassi', 'STUDENT', 'ACTIVE', NULL, false),
  ('d1000000-0000-4000-8000-000000000014', NULL, '+212612345678',
   '$2a$12$W2p20geC0GL.Zprz9ZV1Cena2lXEtG5L4G/5EtRYeWv1Za7Ytvrp.', 'Omar', 'Kettani', 'STUDENT', 'ACTIVE', NULL, false)
ON CONFLICT DO NOTHING;

INSERT INTO instructor_categories (instructor_id, license_category) VALUES
  ('d1000000-0000-4000-8000-000000000004', 'B'),
  ('d1000000-0000-4000-8000-000000000005', 'A'),
  ('d1000000-0000-4000-8000-000000000005', 'B')
ON CONFLICT DO NOTHING;

INSERT INTO student_profiles (user_id, license_category, referent_instructor_id, registration_date) VALUES
  ('d1000000-0000-4000-8000-000000000011', 'B', 'd1000000-0000-4000-8000-000000000004', current_date - 10),
  ('d1000000-0000-4000-8000-000000000012', 'B', 'd1000000-0000-4000-8000-000000000005', current_date - 60),
  ('d1000000-0000-4000-8000-000000000013', 'A', 'd1000000-0000-4000-8000-000000000005', current_date - 113),
  ('d1000000-0000-4000-8000-000000000014', 'B', NULL, current_date - 3)
ON CONFLICT DO NOTHING;

-- Offres et forfaits -------------------------------------------------------------------
-- Règle du registre : la somme des mouvements d'un forfait = son solde disponible.
INSERT INTO package_offers (id, name, license_category, driving_minutes, mock_exams, validity_days) VALUES
  ('d2000000-0000-4000-8000-000000000001', 'Permis B - 20 heures', 'B', 1200, 2, 180),
  ('d2000000-0000-4000-8000-000000000002', 'Permis B - 10 heures', 'B', 600, 1, 90),
  ('d2000000-0000-4000-8000-000000000003', 'Permis A - 15 heures', 'A', 900, 1, 120)
ON CONFLICT DO NOTHING;

INSERT INTO student_packages (id, student_id, offer_id, status, starts_on, expires_on, total_minutes, total_mock_exams)
VALUES
  ('d3000000-0000-4000-8000-000000000011', 'd1000000-0000-4000-8000-000000000011',
   'd2000000-0000-4000-8000-000000000001', 'ACTIVE', current_date - 10, current_date + 170, 1200, 2),
  ('d3000000-0000-4000-8000-000000000012', 'd1000000-0000-4000-8000-000000000012',
   'd2000000-0000-4000-8000-000000000002', 'ACTIVE', current_date - 60, current_date + 30, 90, 1),
  ('d3000000-0000-4000-8000-000000000013', 'd1000000-0000-4000-8000-000000000013',
   'd2000000-0000-4000-8000-000000000003', 'ACTIVE', current_date - 113, current_date + 7, 900, 1)
ON CONFLICT DO NOTHING;

INSERT INTO package_ledger_entries (id, student_package_id, entry_type, minutes_delta, reason, author_id, created_at)
VALUES
  ('d4000000-0000-4000-8000-000000000011', 'd3000000-0000-4000-8000-000000000011', 'CREDIT', 1200,
   'Achat du forfait', 'd1000000-0000-4000-8000-000000000003', now() - interval '10 days'),
  ('d4000000-0000-4000-8000-000000000012', 'd3000000-0000-4000-8000-000000000012', 'CREDIT', 600,
   'Achat du forfait', 'd1000000-0000-4000-8000-000000000003', now() - interval '60 days'),
  ('d4000000-0000-4000-8000-000000000013', 'd3000000-0000-4000-8000-000000000012', 'ADJUST', -510,
   'Reprise des heures déjà effectuées avant EduDrive', 'd1000000-0000-4000-8000-000000000003', now() - interval '59 days'),
  ('d4000000-0000-4000-8000-000000000014', 'd3000000-0000-4000-8000-000000000013', 'CREDIT', 900,
   'Achat du forfait', 'd1000000-0000-4000-8000-000000000003', now() - interval '113 days')
ON CONFLICT DO NOTHING;

-- RGPD : une demande d'effacement à traiter par l'admin -----------------------------
INSERT INTO erasure_requests (id, user_id, status, reason, requested_at) VALUES
  ('d5000000-0000-4000-8000-000000000014', 'd1000000-0000-4000-8000-000000000014', 'REQUESTED',
   'Je ne passe finalement pas le permis.', now() - interval '1 day')
ON CONFLICT DO NOTHING;

INSERT INTO audit_logs (id, occurred_at, actor_id, module, action, entity_type, entity_id, new_values) VALUES
  ('d6000000-0000-4000-8000-000000000014', now() - interval '1 day', 'd1000000-0000-4000-8000-000000000014',
   'ADMINISTRATION', 'ERASURE_REQUESTED', 'USER', 'd1000000-0000-4000-8000-000000000014',
   '{"requestId": "d5000000-0000-4000-8000-000000000014"}')
ON CONFLICT DO NOTHING;
