-- M1 - Lien d'activation de l'email. Même ligne que le code : même durée, et utiliser l'un ferme l'autre.
-- Seule l'empreinte du jeton est conservée.
ALTER TABLE one_time_codes ADD COLUMN link_hash varchar(64) UNIQUE;
