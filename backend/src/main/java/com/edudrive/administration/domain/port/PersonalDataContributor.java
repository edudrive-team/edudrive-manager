package com.edudrive.administration.domain.port;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Contribution d'un domaine à l'export et à l'effacement des données personnelles (cahier §3.5.9,
 * REPARTITION §5).
 * Chaque module (M1, M2, M3, M4) déclare un bean qui implémente ce port pour SES tables : M1
 * rassemble les contributions sans jamais lire les tables des autres.
 *
 * <p>Export : appelé dans la transaction de l'export. Une exception fait échouer tout l'export
 * (503) : un export incomplet ne doit pas passer pour complet.
 *
 * <p>Effacement (seulement pour un élève, après validation par l'admin) : tous les domaines sont
 * appelés dans UNE transaction ; une exception annule l'effacement partout. Les fichiers déclarés
 * par {@link #files} sont supprimés par M1 après le commit : le domaine ne s'en occupe pas.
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

  /**
   * Raisons d'attendre avant d'effacer (par exemple : « leçon à venir le 12/01 »), lisibles par
   * l'admin. Liste vide : rien n'empêche l'effacement.
   */
  default List<String> erasureBlockers(UUID userId) {
    return List.of();
  }

  /**
   * Efface ou anonymise les données de la personne dans ce domaine. Ce qui doit être conservé
   * (preuve comptable, sécurité) est gardé sans ce qui identifie la personne. Rejouable sans effet
   * (même requestId ou non). Pas de REQUIRES_NEW ni de commit anticipé.
   */
  void erase(UUID userId, UUID requestId);

  /** name : nom du fichier dans l'archive (sans dossier) ; storageKey : clé FileStorage. */
  record PersonalFile(String name, String storageKey) {}
}
