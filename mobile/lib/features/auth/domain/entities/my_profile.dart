import 'contacts.dart';
import 'user_role.dart';

/// Profil de l'utilisateur connecté (`GET /api/v1/me`).
class MyProfile {
  const MyProfile({
    required this.id,
    required this.role,
    required this.firstName,
    required this.lastName,
    required this.email,
    required this.phone,
    required this.version,
    required this.student,
    required this.photoPath,
    this.pending = PendingContacts.none,
    this.hasPassword = true,
  });

  final String id;
  final UserRole role;
  final String firstName;
  final String lastName;
  final String? email;
  final String? phone;

  /// Version pour la modification (verrou optimiste : `expectedVersion`).
  final int version;

  /// Présent seulement pour un élève.
  final StudentInfo? student;

  /// Chemin API de la photo (téléchargement authentifié), ou null.
  final String? photoPath;

  /// Email ou téléphone à confirmer.
  final PendingContacts pending;

  /// Faux pour un compte ouvert avec Google dont le titulaire n'a pas choisi de mot de passe.
  final bool hasPassword;
}

class StudentInfo {
  const StudentInfo({
    required this.licenseCategory,
    required this.status,
    required this.referentInstructorId,
    this.licenseCategoryLocked = false,
  });

  final String licenseCategory;
  final StudentStatus status;
  final String? referentInstructorId;

  /// Une leçon a déjà été confirmée : seul le secrétariat change la catégorie.
  final bool licenseCategoryLocked;
}
