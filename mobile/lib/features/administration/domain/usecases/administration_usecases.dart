import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/contacts.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/domain/entities/failure.dart';
import '../../../auth/domain/entities/paged.dart';
import '../../../auth/domain/entities/person_rules.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../entities/accounts.dart';
import '../entities/audit.dart';
import '../entities/documents.dart';
import '../entities/privacy.dart';
import '../entities/role_rights.dart';
import '../entities/school.dart';
import '../repositories/administration_repositories.dart';

// ---- Élèves et personnel ----

class SearchStudents {
  const SearchStudents(this._repository);
  final AccountAdminRepository _repository;

  Future<Paged<StudentAccount>> call(StudentSearch search) => _repository.searchStudents(search);
}

/// Fiche d'un élève (secrétariat et admin).
class GetStudent {
  const GetStudent(this._repository);
  final AccountAdminRepository _repository;

  Future<StudentAccount> call(String id) => _repository.student(id);
}

/// Inscription au guichet : email ou téléphone obligatoire, il reçoit l'invitation.
class RegisterStudentAtDesk {
  const RegisterStudentAtDesk(this._repository);
  final AccountAdminRepository _repository;

  Future<StudentAccount> call(NewStudent student) {
    requireContact(student.email, student.phone);
    _requireNames(student.firstName, student.lastName);
    return _repository.createStudent(student);
  }
}

class UpdateStudent {
  const UpdateStudent(this._repository);
  final AccountAdminRepository _repository;

  Future<StudentAccount> call(StudentAccount current, StudentChanges changes) {
    requireContact(changes.email, changes.phone, savedEmail: current.email, savedPhone: current.phone);
    _requireNames(changes.firstName, changes.lastName);
    return _repository.updateStudent(current.id, expectedVersion: current.version, changes: changes);
  }

  Future<StudentAccount> setReferent(StudentAccount student, String? instructorId) =>
      _repository.setReferent(student.id, instructorId);
}

class SearchStaff {
  const SearchStaff(this._repository);
  final AccountAdminRepository _repository;

  Future<Paged<StaffMember>> call({UserRole? role, String? text, int page = 0, int size = 20}) =>
      _repository.searchStaff(role: role, text: text, page: page, size: size);

  /// Moniteurs actifs qui enseignent [category] : les seuls que le serveur accepte comme référents.
  Future<List<StaffMember>> qualifiedInstructors(String category) async {
    final all = <StaffMember>[];
    for (var page = 0;; page++) {
      final result = await call(role: UserRole.instructor, page: page, size: 100);
      all.addAll(result.items);
      if (result.items.isEmpty || all.length >= result.total) break;
    }
    return [
      for (final m in all)
        if (m.accountStatus == AccountStatus.active && m.categories.contains(category)) m,
    ];
  }
}

class ManageStaff {
  const ManageStaff(this._repository);
  final AccountAdminRepository _repository;

  Future<StaffMember> member(String id) => _repository.staffMember(id);

  Future<StaffMember> create(NewStaffMember member) {
    if (member.role == UserRole.student) {
      throw const DomainFailure(code: 'VALIDATION_FAILED', message: 'Un élève s\'inscrit comme élève.');
    }
    requireContact(member.email, member.phone);
    _requireNames(member.firstName, member.lastName);
    return _repository.createStaff(member);
  }

  Future<StaffMember> update(StaffMember current, StaffChanges changes) {
    requireContact(changes.email, changes.phone, savedEmail: current.email, savedPhone: current.phone);
    _requireNames(changes.firstName, changes.lastName);
    return _repository.updateStaff(current.id, expectedVersion: current.version, changes: changes);
  }

  Future<StaffMember> setCategories(StaffMember instructor, Set<String> categories) =>
      _repository.setCategories(instructor.id, expectedVersion: instructor.version, categories: categories);

  Future<void> setAccountStatus(String userId, AccountStatus status) => _repository.setAccountStatus(userId, status);

  Future<void> resetTotp(String adminId) => _repository.resetTotp(adminId);
}

/// Invitation et contacts en attente d'un compte géré par l'école.
class ManageAccountContacts {
  const ManageAccountContacts(this._repository);
  final AccountAdminRepository _repository;

  Future<void> resendInvitation(AccountKind account, String id) => _repository.resendInvitation(account, id);

  ContactVerification of(AccountKind account, String id) => _AccountContact(_repository, account, id);
}

class _AccountContact implements ContactVerification {
  const _AccountContact(this._repository, this._account, this._id);
  final AccountAdminRepository _repository;
  final AccountKind _account;
  final String _id;

  @override
  Future<void> sendCode(ContactKind kind) => _repository.sendContactCode(_account, _id, kind);

  @override
  Future<void> confirm(ContactKind kind, String code) => _repository.confirmContact(_account, _id, kind, code);

  @override
  Future<void> cancel(ContactKind kind) => _repository.cancelContact(_account, _id, kind);
}

// ---- Journal d'audit ----

class BrowseAuditLog {
  const BrowseAuditLog(this._repository);
  final AuditRepository _repository;

  Future<Paged<AuditRecord>> call(AuditFilter filter) {
    if (filter.from != null && filter.to != null && filter.to!.isBefore(filter.from!)) {
      throw const DomainFailure(
          code: 'VALIDATION_FAILED',
          message: 'La date de fin précède la date de début.',
          fields: {'to': 'La date de fin précède la date de début.'});
    }
    return _repository.search(filter);
  }

  Future<AuditRecord> record(String id) => _repository.record(id);

  Future<AuditFacets> facets() => _repository.facets();

  /// Connexions du personnel en dehors des horaires d'ouverture (§3.4.1).
  Future<Paged<AuditRecord>> offHoursAccesses({int page = 0}) =>
      _repository.search(AuditFilter(action: 'OFF_HOURS_ACCESS', page: page));
}

// ---- Configuration ----

class GetSchoolInfo {
  const GetSchoolInfo(this._repository);
  final SettingsRepository _repository;

  Future<SchoolInfo> call() => _repository.schoolInfo();
}

class ManageSettings {
  const ManageSettings(this._repository);
  final SettingsRepository _repository;

  Future<SchoolSettings> current() => _repository.settings();

  Future<List<ManagedCategory>> categories() => _repository.licenseCategories();

  Future<List<ManagedCategory>> setCategoryActive(String code, bool active) =>
      _repository.setCategoryActive(code, active);

  Future<SchoolSettings> update(SchoolSettings current, SettingsChanges changes) {
    for (final entry in changes.openingHours.entries) {
      if (entry.value.length > 4) {
        throw const DomainFailure(code: 'VALIDATION_FAILED', message: '4 plages par jour au maximum.');
      }
      for (final r in entry.value) {
        if (r.closes.compareTo(r.opens) <= 0) {
          throw DomainFailure(code: 'VALIDATION_FAILED', message: 'Plage $r : la fermeture doit suivre l\'ouverture.');
        }
      }
    }
    if (changes.requiredDocuments.contains(DocumentType.other)) {
      throw const DomainFailure(code: 'VALIDATION_FAILED', message: '« Autre » ne peut pas être obligatoire.');
    }
    return _repository.updateSettings(changes, expectedVersion: current.version);
  }
}

// ---- Droits par rôle ----

class ManageRoles {
  const ManageRoles(this._repository);
  final SettingsRepository _repository;

  Future<List<RoleRights>> matrix() => _repository.roles();

  Future<List<RoleRights>> set(RoleRights role, AdminPermission permission, bool granted) {
    if (!granted && role.locked.contains(permission)) {
      throw const DomainFailure(code: 'PERMISSION_LOCKED', message: 'L\'administrateur garde ce droit.');
    }
    return _repository.setPermission(role.role, permission, granted);
  }
}

// ---- Dossier et photo ----

class ManageMyDocuments {
  const ManageMyDocuments(this._repository);
  final DossierRepository _repository;

  Future<Dossier> dossier() => _repository.myDossier();

  Future<StudentDocument> upload(DocumentType type, LocalFile file, {DateTime? expiresOn}) {
    _checkUpload(type, file, expiresOn);
    return _repository.uploadMyDocument(type, file, expiresOn: expiresOn);
  }

  Future<void> delete(StudentDocument document) => _repository.deleteMyDocument(document.id);

  Future<DownloadedFile> download(StudentDocument document) => _repository.download(document.downloadPath);
}

class ReviewStudentDossier {
  const ReviewStudentDossier(this._repository);
  final DossierRepository _repository;

  Future<Dossier> open(String studentId) => _repository.studentDossier(studentId);

  Future<StudentDocument> upload(String studentId, DocumentType type, LocalFile file, {DateTime? expiresOn}) {
    _checkUpload(type, file, expiresOn);
    return _repository.uploadForStudent(studentId, type, file, expiresOn: expiresOn);
  }

  Future<StudentDocument> validate(String studentId, StudentDocument document, {DateTime? expiresOn}) =>
      _repository.review(studentId, document, decision: ReviewDecision.validated, expiresOn: expiresOn);

  Future<StudentDocument> reject(String studentId, StudentDocument document, {required String reason}) {
    if (reason.trim().isEmpty) {
      throw const DomainFailure(code: 'REASON_REQUIRED', message: 'Motif de refus obligatoire.');
    }
    return _repository.review(studentId, document, decision: ReviewDecision.rejected, reason: reason.trim());
  }

  Future<DownloadedFile> download(StudentDocument document) => _repository.download(document.downloadPath);
}

class ManageProfilePhoto {
  const ManageProfilePhoto(this._repository);
  final DossierRepository _repository;

  Future<void> set(LocalFile file) {
    if (!_imageTypes.contains(file.contentType)) {
      throw const DomainFailure(code: 'UNSUPPORTED_FILE_TYPE', message: 'Photo JPEG ou PNG.');
    }
    if (file.bytes.length > LocalFile.maxPhotoBytes) {
      throw const DomainFailure(code: 'FILE_TOO_LARGE', message: 'Photo de 2 Mo au maximum.');
    }
    return _repository.setMyPhoto(file);
  }

  Future<void> remove() => _repository.removeMyPhoto();

  Future<DownloadedFile> of(String userId) => _repository.photo(userId);
}

// ---- Données personnelles ----

class ManageMyPersonalData {
  const ManageMyPersonalData(this._repository);
  final PrivacyRepository _repository;

  Future<DownloadedFile> export() => _repository.exportMyData();

  Future<ErasureRequest> requestErasure({String? reason}) => _repository.requestErasure(reason: reason?.trim());

  Future<ErasureRequest?> currentRequest() => _repository.myErasureRequest();

  Future<void> cancelRequest() => _repository.cancelErasureRequest();
}

class DecideErasureRequests {
  const DecideErasureRequests(this._repository);
  final PrivacyRepository _repository;

  Future<Paged<ErasureRequestItem>> pending({int page = 0}) => _repository.erasureRequests(page: page);

  Future<ErasureReview> review(String requestId) => _repository.erasureReview(requestId);

  Future<ErasureRequest> approve(ErasureReview review) {
    if (!review.canApprove) {
      throw DomainFailure(
          code: 'ERASURE_BLOCKED',
          message: 'Effacement impossible : ${review.blockers.values.expand((r) => r).join(' ; ')}');
    }
    return _repository.approveErasure(review.item.request);
  }

  Future<ErasureRequest> reject(ErasureRequest request, {required String reason}) {
    if (reason.trim().isEmpty) {
      throw const DomainFailure(code: 'REASON_REQUIRED', message: 'Motif de refus obligatoire.');
    }
    return _repository.rejectErasure(request, reason: reason.trim());
  }
}

// ---- Règles communes (retour immédiat ; le serveur reste l'arbitre) ----

const _imageTypes = {'image/jpeg', 'image/png'};
const _documentTypes = {'application/pdf', ..._imageTypes};

void _requireNames(String firstName, String lastName) {
  requirePersonName(firstName, 'firstName');
  requirePersonName(lastName, 'lastName');
}


void _checkUpload(DocumentType type, LocalFile file, DateTime? expiresOn) {
  final allowed = type == DocumentType.idPhoto ? _imageTypes : _documentTypes;
  if (!allowed.contains(file.contentType)) {
    throw DomainFailure(
        code: 'UNSUPPORTED_FILE_TYPE',
        message: type == DocumentType.idPhoto ? 'Photo JPEG ou PNG.' : 'Fichier PDF, JPEG ou PNG.');
  }
  if (file.bytes.length > LocalFile.maxDocumentBytes) {
    throw const DomainFailure(code: 'FILE_TOO_LARGE', message: 'Fichier de 5 Mo au maximum.');
  }
  if (expiresOn != null && !type.canExpire) {
    throw const DomainFailure(code: 'EXPIRY_NOT_ALLOWED', message: 'Seul le certificat médical a une date d\'expiration.');
  }
}
