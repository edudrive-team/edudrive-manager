import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/contacts.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/data/datasources/api_transport.dart';
import '../../../auth/data/models/auth_models.dart';
import '../../../auth/data/models/json_read.dart';
import '../../../auth/domain/entities/failure.dart';
import '../../../auth/domain/entities/paged.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/entities/audit.dart';
import '../../domain/entities/documents.dart';
import '../../domain/entities/privacy.dart';
import '../../domain/entities/role_rights.dart';
import '../../domain/entities/school.dart';
import '../models/administration_models.dart';

const _admin = '/api/v1/admin';

Map<String, String> _query(Map<String, Object?> values) => {
      for (final e in values.entries)
        if (e.value != null && '${e.value}'.isNotEmpty) e.key: '${e.value}'
    };

/// `/admin/students`, `/admin/staff`, `/admin/accounts`.
class AccountAdminRemoteDataSource {
  AccountAdminRemoteDataSource(this._api);
  final ApiTransport _api;

  Future<Paged<StudentAccount>> searchStudents(StudentSearch s) async => pagedFromJson(
      await _api.callObject(ApiRequest.get('$_admin/students',
          query: _query({
            'q': s.text?.trim(),
            'status': s.status?.apiName,
            'licenseCategory': s.licenseCategory,
            'referentInstructorId': s.referentInstructorId,
            'page': s.page,
            'size': s.size,
          }))),
      AdminModels.student);

  Future<StudentAccount> student(String id) async =>
      AdminModels.student(await _api.callObject(ApiRequest.get('$_admin/students/$id')));

  Future<StudentAccount> createStudent(NewStudent s) async =>
      AdminModels.student(await _api.callObject(ApiRequest('POST', '$_admin/students', json: {
        'email': s.email,
        'phone': s.phone,
        'firstName': s.firstName,
        'lastName': s.lastName,
        'licenseCategory': s.licenseCategory,
        'referentInstructorId': s.referentInstructorId,
      })));

  Future<StudentAccount> updateStudent(String id, int expectedVersion, StudentChanges c) async =>
      AdminModels.student(await _api.callObject(ApiRequest('PUT', '$_admin/students/$id', json: {
        'expectedVersion': expectedVersion,
        'email': c.email,
        'phone': c.phone,
        'firstName': c.firstName,
        'lastName': c.lastName,
        'licenseCategory': c.licenseCategory,
        'studentStatus': c.studentStatus.apiName,
      })));

  Future<StudentAccount> setReferent(String studentId, String? instructorId) async => AdminModels.student(
      await _api.callObject(ApiRequest('PUT', '$_admin/students/$studentId/referent', json: {'instructorId': instructorId})));

  Future<Paged<StaffMember>> searchStaff(UserRole? role, String? text, int page, int size) async => pagedFromJson(
      await _api.callObject(ApiRequest.get('$_admin/staff',
          query: _query({'role': role?.apiName, 'q': text?.trim(), 'page': page, 'size': size}))),
      AdminModels.staff);

  Future<StaffMember> staffMember(String id) async =>
      AdminModels.staff(await _api.callObject(ApiRequest.get('$_admin/staff/$id')));

  Future<StaffMember> createStaff(NewStaffMember m) async =>
      AdminModels.staff(await _api.callObject(ApiRequest('POST', '$_admin/staff', json: {
        'role': m.role.apiName,
        'email': m.email,
        'phone': m.phone,
        'firstName': m.firstName,
        'lastName': m.lastName,
        'categories': m.categories.toList(),
      })));

  Future<StaffMember> updateStaff(String id, int expectedVersion, StaffChanges c) async =>
      AdminModels.staff(await _api.callObject(ApiRequest('PUT', '$_admin/staff/$id', json: {
        'expectedVersion': expectedVersion,
        'email': c.email,
        'phone': c.phone,
        'firstName': c.firstName,
        'lastName': c.lastName,
      })));

  Future<StaffMember> setCategories(String id, int expectedVersion, Set<String> categories) async =>
      AdminModels.staff(await _api.callObject(ApiRequest('PUT', '$_admin/staff/$id/categories',
          json: {'expectedVersion': expectedVersion, 'categories': categories.toList()})));

  Future<void> resendInvitation(AccountKind account, String id) =>
      _api.call(ApiRequest('POST', '$_admin/${account.path}/$id/invitation'));

  static String _contact(AccountKind account, String id, ContactKind kind) =>
      '$_admin/${account.path}/$id/contacts/${kind.apiName}';

  Future<void> sendContactCode(AccountKind account, String id, ContactKind kind) =>
      _api.call(ApiRequest('POST', '${_contact(account, id, kind)}/code'));

  Future<void> confirmContact(AccountKind account, String id, ContactKind kind, String code) =>
      _api.call(ApiRequest('POST', '${_contact(account, id, kind)}/confirm', json: {'code': code}));

  Future<void> cancelContact(AccountKind account, String id, ContactKind kind) =>
      _api.call(ApiRequest('DELETE', _contact(account, id, kind)));

  Future<void> setAccountStatus(String userId, AccountStatus status) =>
      _api.call(ApiRequest('PUT', '$_admin/accounts/$userId/status', json: {'status': status.apiName}));

  Future<void> resetTotp(String adminId) => _api.call(ApiRequest('POST', '$_admin/accounts/$adminId/totp/reset'));
}

/// `/admin/audit-logs` (lecture seule).
class AuditRemoteDataSource {
  AuditRemoteDataSource(this._api);
  final ApiTransport _api;

  Future<Paged<AuditRecord>> search(AuditFilter f) async => pagedFromJson(
      await _api.callObject(ApiRequest.get('$_admin/audit-logs',
          query: _query({
            'from': f.from?.toUtc().toIso8601String(),
            'to': f.to?.toUtc().toIso8601String(),
            'actorId': f.actorId,
            'module': f.module,
            'action': f.action,
            'entityType': f.entityType,
            'entityId': f.entityId,
            'page': f.page,
            'size': f.size,
          }))),
      AdminModels.audit);

  Future<AuditRecord> record(String id) async =>
      AdminModels.audit(await _api.callObject(ApiRequest.get('$_admin/audit-logs/$id')));

  Future<AuditFacets> facets() async {
    final j = await _api.callObject(const ApiRequest.get('$_admin/audit-logs/facets'));
    return AuditFacets(modules: strings(j, 'modules'), actions: strings(j, 'actions'), entityTypes: strings(j, 'entityTypes'));
  }
}

/// `/school` (public) et `/admin/settings`.
class SettingsRemoteDataSource {
  SettingsRemoteDataSource({required this._public, required ApiTransport authorized}) : _api = authorized;
  final ApiTransport _public;
  final ApiTransport _api;

  Future<SchoolInfo> schoolInfo() async =>
      AdminModels.schoolInfo(await _public.callObject(const ApiRequest.get('/api/v1/school')));

  Future<SchoolSettings> settings() async =>
      AdminModels.settings(await _api.callObject(const ApiRequest.get('$_admin/settings')));

  Future<SchoolSettings> update(SettingsChanges c, int expectedVersion) async =>
      AdminModels.settings(await _api.callObject(ApiRequest('PUT', '$_admin/settings', json: {
        'name': c.name,
        'address': c.address,
        'phone': c.phone,
        'email': c.email,
        'openingHours': AdminModels.hoursToJson(c.openingHours),
        'requiredDocuments': [for (final d in c.requiredDocuments) d.apiName],
        'lowBalanceMinutes': c.lowBalanceMinutes,
        'expiringWithinDays': c.expiringWithinDays,
        'meetingPoints': [
          for (final p in c.meetingPoints)
            {'id': ?p.id, 'name': p.name, 'address': p.address, 'latitude': p.latitude, 'longitude': p.longitude}
        ],
        'reminderDays': c.reminderDays,
        'expectedVersion': expectedVersion,
      })));

  Future<List<ManagedCategory>> categories() async =>
      _categories(await _api.callList(const ApiRequest.get('$_admin/license-categories')));

  Future<List<ManagedCategory>> setCategoryActive(String code, bool active) async => _categories(await _api.callList(
      ApiRequest('PUT', '$_admin/license-categories/${Uri.encodeComponent(code)}', json: {'active': active})));

  Future<List<RoleRights>> roles() async => _roles(await _api.callObject(const ApiRequest.get('$_admin/roles')));

  Future<List<RoleRights>> setPermission(UserRole role, AdminPermission permission, bool granted) async =>
      _roles(await _api.callObject(ApiRequest(
          'PUT', '$_admin/roles/${role.apiName}/permissions/${permission.apiName}',
          json: {'granted': granted})));

  static List<RoleRights> _roles(Map<String, dynamic> json) => [
        for (final r in objects(json, 'roles'))
          RoleRights(
            role: UserRole.fromApi(str(r, 'role')),
            granted: AdminPermission.fromApi(r['permissions'] as List<dynamic>),
            locked: AdminPermission.fromApi(r['locked'] as List<dynamic>),
          ),
      ];

  static List<ManagedCategory> _categories(List<dynamic> json) =>
      [for (final c in json) AdminModels.category(c as Map<String, dynamic>)];
}

/// Pièces justificatives et photo de profil.
class DossierRemoteDataSource {
  DossierRemoteDataSource(this._api);
  final ApiTransport _api;

  Future<Dossier> myDossier() async =>
      AdminModels.dossier(await _api.callObject(const ApiRequest.get('/api/v1/me/documents')));

  Future<StudentDocument> upload(String path, DocumentType type, LocalFile file, DateTime? expiresOn) async =>
      AdminModels.document(await _api.callObject(ApiRequest('POST', path,
          fields: {'type': type.apiName, if (expiresOn != null) 'expiresOn': apiDate(expiresOn)},
          files: [UploadFile(field: 'file', fileName: file.name, contentType: file.contentType, bytes: file.bytes)])));

  Future<void> deleteMyDocument(String id) => _api.call(ApiRequest('DELETE', '/api/v1/me/documents/$id'));

  Future<Dossier> studentDossier(String studentId) async =>
      AdminModels.dossier(await _api.callObject(ApiRequest.get('$_admin/students/$studentId/dossier')));

  Future<StudentDocument> review(String studentId, StudentDocument d, ReviewDecision decision, String? reason,
          DateTime? expiresOn) async =>
      AdminModels.document(await _api.callObject(ApiRequest('PUT', '$_admin/students/$studentId/documents/${d.id}/review',
          json: {
            'decision': decision.apiName,
            'reason': reason,
            'expiresOn': expiresOn == null ? null : apiDate(expiresOn),
            'expectedVersion': d.version,
          })));

  Future<DownloadedFile> download(String path) async {
    if (!path.startsWith('/api/v1/')) {
      throw const DomainFailure(code: 'INVALID_PATH', message: 'Téléchargement hors de l\'API refusé.');
    }
    return AdminModels.downloaded(await _api.download(ApiRequest.get(path)), fallbackName: 'piece');
  }

  Future<void> setMyPhoto(LocalFile file) => _api.call(ApiRequest('PUT', '/api/v1/me/photo',
      files: [UploadFile(field: 'file', fileName: file.name, contentType: file.contentType, bytes: file.bytes)]));

  Future<void> removeMyPhoto() => _api.call(const ApiRequest('DELETE', '/api/v1/me/photo'));

  Future<DownloadedFile> photo(String userId) async =>
      AdminModels.downloaded(await _api.download(ApiRequest.get('/api/v1/users/$userId/photo')), fallbackName: 'photo');
}

/// Export et effacement des données personnelles.
class PrivacyRemoteDataSource {
  PrivacyRemoteDataSource(this._api);
  final ApiTransport _api;

  Future<DownloadedFile> export() async => AdminModels.downloaded(
      await _api.download(const ApiRequest.get('/api/v1/me/personal-data')),
      fallbackName: 'mes-donnees.zip');

  Future<ErasureRequest> request(String? reason) async => AdminModels.erasure(
      await _api.callObject(ApiRequest('POST', '/api/v1/me/erasure-request', json: {'reason': reason})));

  Future<ErasureRequest?> mine() async {
    try {
      return AdminModels.erasure(await _api.callObject(const ApiRequest.get('/api/v1/me/erasure-request')));
    } on DomainFailure catch (e) {
      if (e.code == 'NO_ERASURE_REQUEST') return null;
      rethrow;
    }
  }

  Future<void> cancel() => _api.call(const ApiRequest('DELETE', '/api/v1/me/erasure-request'));

  Future<Paged<ErasureRequestItem>> list(ErasureStatus status, int page, int size) async => pagedFromJson(
      await _api.callObject(ApiRequest.get('$_admin/erasure-requests',
          query: {'status': status.apiName, 'page': '$page', 'size': '$size'})),
      AdminModels.erasureItem);

  Future<ErasureReview> review(String id) async =>
      AdminModels.erasureReview(await _api.callObject(ApiRequest.get('$_admin/erasure-requests/$id')));

  Future<ErasureRequest> approve(ErasureRequest r) async => AdminModels.erasure(await _api.callObject(
      ApiRequest('POST', '$_admin/erasure-requests/${r.id}/approve', json: {'expectedVersion': r.version})));

  Future<ErasureRequest> reject(ErasureRequest r, String reason) async => AdminModels.erasure(await _api.callObject(
      ApiRequest('POST', '$_admin/erasure-requests/${r.id}/reject',
          json: {'expectedVersion': r.version, 'reason': reason})));
}
