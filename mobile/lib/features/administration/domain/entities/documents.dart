import 'dart:typed_data';

/// Types de pièces (§3.3.1). Seul le certificat médical peut expirer.
enum DocumentType {
  nationalId,
  idPhoto,
  medicalCertificate,
  proofOfAddress,
  other;

  static DocumentType fromApi(String v) => switch (v) {
        'NATIONAL_ID' => DocumentType.nationalId,
        'ID_PHOTO' => DocumentType.idPhoto,
        'MEDICAL_CERTIFICATE' => DocumentType.medicalCertificate,
        'PROOF_OF_ADDRESS' => DocumentType.proofOfAddress,
        'OTHER' => DocumentType.other,
        _ => throw ArgumentError('Type de pièce inconnu : $v'),
      };

  String get apiName => switch (this) {
        DocumentType.nationalId => 'NATIONAL_ID',
        DocumentType.idPhoto => 'ID_PHOTO',
        DocumentType.medicalCertificate => 'MEDICAL_CERTIFICATE',
        DocumentType.proofOfAddress => 'PROOF_OF_ADDRESS',
        DocumentType.other => 'OTHER',
      };

  bool get canExpire => this == DocumentType.medicalCertificate;
}

/// État affiché d'une pièce : EXPIRED est calculé (certificat dont la date est passée).
enum DocumentStatus {
  pending,
  validated,
  rejected,
  expired;

  static DocumentStatus fromApi(String v) => DocumentStatus.values.byName(v.toLowerCase());
}

/// État d'une ligne de la liste des pièces : MISSING si aucune pièce de ce type.
enum ChecklistStatus {
  missing,
  pending,
  validated,
  rejected,
  expired;

  static ChecklistStatus fromApi(String v) => ChecklistStatus.values.byName(v.toLowerCase());
}

enum ReviewDecision {
  validated,
  rejected;

  String get apiName => name.toUpperCase();
}

class StudentDocument {
  const StudentDocument({
    required this.id,
    required this.type,
    required this.typeLabel,
    required this.status,
    required this.expiresOn,
    required this.fileName,
    required this.contentType,
    required this.sizeBytes,
    required this.uploadedAt,
    required this.reviewedAt,
    required this.rejectionReason,
    required this.downloadPath,
    required this.version,
  });

  final String id;
  final DocumentType type;
  final String typeLabel;
  final DocumentStatus status;
  final DateTime? expiresOn;
  final String fileName;
  final String contentType;
  final int sizeBytes;
  final DateTime uploadedAt;
  final DateTime? reviewedAt;
  final String? rejectionReason;

  /// Téléchargement uniquement par l'API, avec le jeton (jamais d'URL publique).
  final String downloadPath;
  final int version;
}

class ChecklistItem {
  const ChecklistItem({
    required this.type,
    required this.label,
    required this.required,
    required this.status,
    required this.documentId,
  });

  final DocumentType type;
  final String label;
  final bool required;
  final ChecklistStatus status;
  final String? documentId;
}

/// Dossier d'un élève : pièces exigées et pièces envoyées.
class Dossier {
  const Dossier({required this.studentId, required this.complete, required this.checklist, required this.documents});

  final String studentId;
  final bool complete;
  final List<ChecklistItem> checklist;
  final List<StudentDocument> documents;

  List<ChecklistItem> get missingOrInvalid => checklist
      .where((i) => i.required && i.status != ChecklistStatus.validated && i.status != ChecklistStatus.pending)
      .toList();
}

/// Fichier choisi sur l'appareil, à envoyer. Types acceptés : PDF, JPEG, PNG.
class LocalFile {
  const LocalFile({required this.name, required this.contentType, required this.bytes});

  final String name;
  final String contentType;
  final Uint8List bytes;

  static const maxDocumentBytes = 5 * 1024 * 1024;
  static const maxPhotoBytes = 2 * 1024 * 1024;
}

/// Fichier téléchargé (pièce, photo, export ZIP).
class DownloadedFile {
  const DownloadedFile({required this.fileName, required this.contentType, required this.bytes});

  final String fileName;
  final String contentType;
  final Uint8List bytes;
}
