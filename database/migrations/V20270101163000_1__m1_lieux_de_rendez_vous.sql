-- M1 : lieux de rendez-vous de l'auto-école (cahier §3.4.2).
-- [{"id":"<uuid>","name":"Gare","address":"...","latitude":33.59,"longitude":-7.61}, ...]
-- id est stable : les autres modules peuvent le garder comme référence.
ALTER TABLE school_settings
    ADD COLUMN meeting_points jsonb NOT NULL DEFAULT '[]';
