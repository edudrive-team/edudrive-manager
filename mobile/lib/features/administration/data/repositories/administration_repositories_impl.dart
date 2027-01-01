import '../../../auth/domain/entities/contacts.dart';
import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/domain/entities/paged.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/entities/audit.dart';
import '../../domain/entities/documents.dart';
import '../../domain/entities/privacy.dart';
import '../../domain/entities/role_rights.dart';
import '../../domain/entities/school.dart';
import '../../domain/repositories/administration_repositories.dart';
import '../datasources/administration_remote_data_sources.dart';

class AccountAdminRepositoryImpl implements AccountAdminRepository {
  AccountAdminRepositoryImpl(this._remote);
  final AccountAdminRemoteDataSource _remote;

  @override
  Future<Paged<StudentAccount>> searchStudents(StudentSearch search) => _remote.searchStudents(search);
  @override
  Future<StudentAccount> student(String id) => _remote.student(id);
  @override
  Future<StudentAccount> createStudent(NewStudent student) => _remote.createStudent(student);
  @override
  Future<StudentAccount> updateStudent(String id, {required int expectedVersion, required StudentChanges changes}) =>
      _remote.updateStudent(id, expectedVersion, changes);
  @override
  Future<StudentAccount> setReferent(String studentId, String? instructorId) => _remote.setReferent(studentId, instructorId);
  @override
  Future<Paged<StaffMember>> searchStaff({UserRole? role, String? text, int page = 0, int size = 20}) =>
      _remote.searchStaff(role, text, page, size);
  @override
  Future<StaffMember> staffMember(String id) => _remote.staffMember(id);
  @override
  Future<StaffMember> createStaff(NewStaffMember member) => _remote.createStaff(member);
  @override
  Future<StaffMember> updateStaff(String id, {required int expectedVersion, required StaffChanges changes}) =>
      _remote.updateStaff(id, expectedVersion, changes);
  @override
  Future<StaffMember> setCategories(String instructorId, {required int expectedVersion, required Set<String> categories}) =>
      _remote.setCategories(instructorId, expectedVersion, categories);
  @override
  Future<void> resendInvitation(AccountKind account, String id) => _remote.resendInvitation(account, id);
  @override
  Future<void> sendContactCode(AccountKind account, String id, ContactKind kind) =>
      _remote.sendContactCode(account, id, kind);
  @override
  Future<void> confirmContact(AccountKind account, String id, ContactKind kind, String code) =>
      _remote.confirmContact(account, id, kind, code);
  @override
  Future<void> cancelContact(AccountKind account, String id, ContactKind kind) =>
      _remote.cancelContact(account, id, kind);
  @override
  Future<void> setAccountStatus(String userId, AccountStatus status) => _remote.setAccountStatus(userId, status);
  @override
  Future<void> resetTotp(String adminId) => _remote.resetTotp(adminId);
}

class AuditRepositoryImpl implements AuditRepository {
  AuditRepositoryImpl(this._remote);
  final AuditRemoteDataSource _remote;

  @override
  Future<Paged<AuditRecord>> search(AuditFilter filter) => _remote.search(filter);
  @override
  Future<AuditRecord> record(String id) => _remote.record(id);
  @override
  Future<AuditFacets> facets() => _remote.facets();
}

class SettingsRepositoryImpl implements SettingsRepository {
  SettingsRepositoryImpl(this._remote);
  final SettingsRemoteDataSource _remote;

  @override
  Future<SchoolInfo> schoolInfo() => _remote.schoolInfo();
  @override
  Future<SchoolSettings> settings() => _remote.settings();
  @override
  Future<SchoolSettings> updateSettings(SettingsChanges changes, {required int expectedVersion}) =>
      _remote.update(changes, expectedVersion);
  @override
  Future<List<ManagedCategory>> licenseCategories() => _remote.categories();
  @override
  Future<List<ManagedCategory>> setCategoryActive(String code, bool active) => _remote.setCategoryActive(code, active);
  @override
  Future<List<RoleRights>> roles() => _remote.roles();
  @override
  Future<List<RoleRights>> setPermission(UserRole role, AdminPermission permission, bool granted) =>
      _remote.setPermission(role, permission, granted);
}

class DossierRepositoryImpl implements DossierRepository {
  DossierRepositoryImpl(this._remote);
  final DossierRemoteDataSource _remote;

  @override
  Future<Dossier> myDossier() => _remote.myDossier();
  @override
  Future<StudentDocument> uploadMyDocument(DocumentType type, LocalFile file, {DateTime? expiresOn}) =>
      _remote.upload('/api/v1/me/documents', type, file, expiresOn);
  @override
  Future<void> deleteMyDocument(String documentId) => _remote.deleteMyDocument(documentId);
  @override
  Future<Dossier> studentDossier(String studentId) => _remote.studentDossier(studentId);
  @override
  Future<StudentDocument> uploadForStudent(String studentId, DocumentType type, LocalFile file, {DateTime? expiresOn}) =>
      _remote.upload('/api/v1/admin/students/$studentId/documents', type, file, expiresOn);
  @override
  Future<StudentDocument> review(String studentId, StudentDocument document,
          {required ReviewDecision decision, String? reason, DateTime? expiresOn}) =>
      _remote.review(studentId, document, decision, reason, expiresOn);
  @override
  Future<DownloadedFile> download(String downloadPath) => _remote.download(downloadPath);
  @override
  Future<void> setMyPhoto(LocalFile file) => _remote.setMyPhoto(file);
  @override
  Future<void> removeMyPhoto() => _remote.removeMyPhoto();
  @override
  Future<DownloadedFile> photo(String userId) => _remote.photo(userId);
}

class PrivacyRepositoryImpl implements PrivacyRepository {
  PrivacyRepositoryImpl(this._remote);
  final PrivacyRemoteDataSource _remote;

  @override
  Future<DownloadedFile> exportMyData() => _remote.export();
  @override
  Future<ErasureRequest> requestErasure({String? reason}) => _remote.request(reason);
  @override
  Future<ErasureRequest?> myErasureRequest() => _remote.mine();
  @override
  Future<void> cancelErasureRequest() => _remote.cancel();
  @override
  Future<Paged<ErasureRequestItem>> erasureRequests(
          {ErasureStatus status = ErasureStatus.requested, int page = 0, int size = 20}) =>
      _remote.list(status, page, size);
  @override
  Future<ErasureReview> erasureReview(String requestId) => _remote.review(requestId);
  @override
  Future<ErasureRequest> approveErasure(ErasureRequest request) => _remote.approve(request);
  @override
  Future<ErasureRequest> rejectErasure(ErasureRequest request, {required String reason}) =>
      _remote.reject(request, reason);
}
