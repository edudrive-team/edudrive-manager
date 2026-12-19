package com.edudrive.administration.domain.port;

import java.io.IOException;
import java.io.InputStream;
import java.util.Optional;

/**
 * Stockage de fichiers privés. Le service réel est attribué à M4 ; M1 fournit une implémentation
 * locale (LocalFileStorage) pour le développement et la démo.
 *
 * <p>Contrat pour une autre implémentation :
 *
 * <ul>
 *   <li>Aucune URL publique : le contenu ne sort que par open(), appelé par l'API après contrôle des
 *       droits.
 *   <li>La clé est choisie par le stockage, jamais dérivée du nom envoyé par l'utilisateur.
 *   <li>save() n'expose jamais un fichier partiel : tout ou rien.
 *   <li>delete() est idempotent.
 * </ul>
 */
public interface FileStorage {
  /** Range le contenu et renvoie sa clé. */
  String save(InputStream content) throws IOException;

  /** Contenu d'une clé, vide si elle n'existe pas. L'appelant ferme le flux. */
  Optional<InputStream> open(String key) throws IOException;

  void delete(String key) throws IOException;
}
