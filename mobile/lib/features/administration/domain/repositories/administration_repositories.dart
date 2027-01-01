import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/contacts.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/domain/entities/paged.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../entities/accounts.dart';
import '../entities/audit.dart';
import '../entities/documents.dart';
import '../entities/privacy.dart';
import '../entities/role_rights.dart';
import '../entities/school.dart';

/// Élèves, personnel et comptes (secrétariat ; certaines actions réservées à l'admin).
abstract interface class AccountAdminRepository {
  Future<Paged<StudentAccount>> searchStudents(StudentSearch search);

  Future<StudentAccount> student(String id);

  Future<StudentAccount> createStudent(NewStudent student);

  Future<StudentAccount> updateStudent(String id, {required int expectedVersion, required StudentChanges changes});

  /// [instructorId] null : retirer le référent.
  Future<StudentAccount> setReferent(String studentId, String? instructorId);

  Future<Paged<StaffMember>> searchStaff({UserRole? role, String? text, int page = 0, int size = 20});

  Future<StaffMember> staffMember(String id);

  Future<StaffMember> createStaff(NewStaffMember member);

  Future<StaffMember> updateStaff(String id, {required int expectedVersion, required StaffChanges changes});

  Future<StaffMember> setCategories(String instructorId, {required int expectedVersion, required Set<String> categories});

  /// Nouveau lien pour choisir son mot de passe ; le précédent ne fonctionne plus.
  Future<void> resendInvitation(AccountKind account, String id);

  /// Confirmation d'un contact au guichet, avec le code que la personne a reçu.
  Future<void> sendContactCode(AccountKind account, String id, ContactKind kind);

  Future<void> confirmContact(AccountKind account, String id, ContactKind kind, String code);

  Future<void> cancelContact(AccountKind account, String id, ContactKind kind);

  /// Activer, désactiver ou verrouiller un compte ; ses sessions sont fermées (admin).
  Future<void> setAccountStatus(String userId, AccountStatus status);

  /// Téléphone perdu : TOTP d'un autre administrateur réinitialisé (admin).
  Future<void> resetTotp(String adminId);
}

/// Journal d'audit, en lecture seule (admin).
abstract interface class AuditRepository {
  Future<Paged<AuditRecord>> search(AuditFilter filter);

  Future<AuditRecord> record(String id);

  Future<AuditFacets> facets();
}

abstract interface class SettingsRepository {
  /// Public, sans connexion.
  Future<SchoolInfo> schoolInfo();

  Future<SchoolSettings> settings();

  Future<SchoolSettings> updateSettings(SettingsChanges changes, {required int expectedVersion});

  /// Toutes les catégories, y compris désactivées (administrateur).
  Future<List<ManagedCategory>> licenseCategories();

  /// Renvoie la liste à jour.
  Future<List<ManagedCategory>> setCategoryActive(String code, bool active);

  /// Droits de chaque rôle (administrateur).
  Future<List<RoleRights>> roles();

  /// Renvoie la matrice à jour.
  Future<List<RoleRights>> setPermission(UserRole role, AdminPermission permission, bool granted);
}

/// Dossier élève, pièces justificatives et photo de profil.
abstract interface class DossierRepository {
  Future<Dossier> myDossier();

  Future<StudentDocument> uploadMyDocument(DocumentType type, LocalFile file, {DateTime? expiresOn});

  Future<void> deleteMyDocument(String documentId);

  /// Consultation tracée dans l'audit (§4).
  Future<Dossier> studentDossier(String studentId);

  Future<StudentDocument> uploadForStudent(String studentId, DocumentType type, LocalFile file, {DateTime? expiresOn});

  Future<StudentDocument> review(String studentId, StudentDocument document,
      {required ReviewDecision decision, String? reason, DateTime? expiresOn});

  /// [downloadPath] tel que renvoyé par l'API ; téléchargement tracé.
  Future<DownloadedFile> download(String downloadPath);

  Future<void> setMyPhoto(LocalFile file);

  Future<void> removeMyPhoto();

  /// Visible par l'intéressé, le secrétariat, l'admin et le moniteur référent.
  Future<DownloadedFile> photo(String userId);
}

/// Données personnelles (§3.5.9).
abstract interface class PrivacyRepository {
  /// Archive ZIP (donnees.json et fichiers) ; une demande toutes les 5 minutes.
  Future<DownloadedFile> exportMyData();

  Future<ErasureRequest> requestErasure({String? reason});

  /// Dernière demande, ou null.
  Future<ErasureRequest?> myErasureRequest();

  Future<void> cancelErasureRequest();

  Future<Paged<ErasureRequestItem>> erasureRequests({ErasureStatus status = ErasureStatus.requested, int page = 0, int size = 20});

  Future<ErasureReview> erasureReview(String requestId);

  /// Irréversible : anonymisation dans tous les domaines.
  Future<ErasureRequest> approveErasure(ErasureRequest request);

  Future<ErasureRequest> rejectErasure(ErasureRequest request, {required String reason});
}
