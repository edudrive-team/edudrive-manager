import '../entities/documents.dart';

/// Origine d'une pièce choisie sur l'appareil.
enum PickSource { camera, gallery }

/// Choix d'un fichier à envoyer (photo d'une pièce au guichet). Null si l'utilisateur renonce.
abstract interface class DocumentPicker {
  /// [portrait] : photo de profil, réduite pour tenir sous 2 Mo.
  Future<LocalFile?> pick(PickSource source, {bool portrait = false});
}

/// Fichiers téléchargés : gardés dans le stockage privé de l'application, puis ouverts ou partagés.
/// Même principe que `CalendarFiles` de M2.
abstract interface class DocumentFiles {
  /// Enregistre le fichier et renvoie son emplacement.
  Future<String> save(DownloadedFile file);

  /// Vrai si une application a pu l'ouvrir.
  Future<bool> open(String handle, String contentType);

  Future<void> share(String handle, DownloadedFile file);
}
