package com.edudrive.administration.domain.port;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Contribution d'un domaine à l'export des données personnelles (cahier §3.5.9, REPARTITION §5).
 * Chaque module (M1, M2, M3, M4) déclare un bean qui implémente ce port pour SES tables : M1
 * rassemble les contributions sans jamais lire les tables des autres.
 *
 * <p>Appelé dans la transaction (lecture) de l'export. Une exception fait échouer tout l'export
 * (503) : un export incomplet ne doit pas passer pour complet.
 */
public interface PersonalDataContributor {
  /** Nom unique de la section dans l'export, en majuscules : "BOOKING", "PEDAGOGY", "FLEET"… */
  String domain();

  /**
   * Données de la personne dans ce domaine. Valeurs sérialisables en JSON : Map, List, String,
   * Number, Boolean, null ; dates en texte ISO-8601. Carte vide si le domaine n'a rien sur elle.
   * Pas de secret (mot de passe, jeton, secret TOTP) ni de donnée d'une autre personne au-delà du
   * nécessaire (par exemple le nom du moniteur d'une leçon).
   */
  Map<String, Object> export(UUID userId);

  /** Fichiers de la personne gardés par le port FileStorage (pièces, photo, PDF…). */
  default List<PersonalFile> files(UUID userId) {
    return List.of();
  }

  /** name : nom du fichier dans l'archive (sans dossier) ; storageKey : clé FileStorage. */
  record PersonalFile(String name, String storageKey) {}
}
