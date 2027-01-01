import 'package:edudrive_mobile/core/config/m1_dependencies.dart';
import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/audit.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/privacy.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/role_rights.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/school.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/administration_repositories.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/document_files.dart';
import 'dart:typed_data';

import 'package:edudrive_mobile/features/auth/data/datasources/biometric_preferences.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/admin_permission.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/contacts.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/license_categories.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/my_profile.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/paged.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/auth/domain/repositories/auth_repository.dart';
import 'package:edudrive_mobile/features/auth/domain/repositories/biometrics.dart';
import 'package:edudrive_mobile/features/auth/presentation/state/biometric_controller.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:edudrive_mobile/features/packages/domain/repositories/package_repository.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import 'auth_app.dart' show FakeGoogleIdentity;

/// Faux dépôts en mémoire pour les écrans de M1 : les écrans passent par les vrais cas d'usage.

StudentPackage package({
  String id = 'p-1',
  String studentId = 's-1',
  PackageStatus status = PackageStatus.active,
  int total = 1200,
  int held = 90,
  int consumed = 1020,
  Set<PackageAlert> alerts = const {PackageAlert.lowBalance},
  DateTime? expiresOn,
}) =>
    StudentPackage(
      id: id,
      studentId: studentId,
      offerId: 'o-1',
      offerName: 'Formule 20 h',
      licenseCategory: 'B',
      status: status,
      startsOn: DateTime(2026, 9, 1),
      expiresOn: expiresOn ?? DateTime(2027, 3, 1),
      totalMinutes: total,
      heldMinutes: held,
      consumedMinutes: consumed,
      availableMinutes: total - held - consumed,
      totalMockExams: 2,
      usedMockExams: 1,
      alerts: alerts,
      version: 1,
    );

StudentAccount student(String id, String first, String last, {StudentStatus status = StudentStatus.active}) =>
    StudentAccount(
      id: id,
      firstName: first,
      lastName: last,
      email: '${first.toLowerCase()}@exemple.ma',
      phone: '0600000000',
      accountStatus: AccountStatus.active,
      licenseCategory: 'B',
      studentStatus: status,
      referentInstructorId: null,
      version: 1,
    );

/// Coordonnées de [s] renvoyées telles quelles.
StudentChanges studentChanges(StudentAccount s) => StudentChanges(
      firstName: s.firstName,
      lastName: s.lastName,
      email: s.email,
      phone: s.phone,
      licenseCategory: s.licenseCategory,
      studentStatus: s.studentStatus,
    );

class FakePackages extends Fake implements PackageRepository {
  StudentPackage? mine;
  List<LedgerEntry> ledgerEntries = [];
  Object? failure;

  @override
  Future<StudentPackage?> myPackage() async {
    if (failure != null) throw failure!;
    return mine;
  }

  @override
  Future<List<LedgerEntry>> myLedger() async {
    if (failure != null) throw failure!;
    return ledgerEntries;
  }

  // ---- Secrétariat ----

  final Map<String, List<StudentPackage>> byStudent = {};
  List<PackageOffer> catalog = [];
  final List<(String, String, DateTime?)> assignments = [];
  final List<({int minutes, String reason, String key})> adjustments = [];

  /// Échec à renvoyer au prochain ajustement (puis effacé).
  Object? nextAdjustFailure;

  @override
  Future<List<StudentPackage>> studentPackages(String studentId) async => byStudent[studentId] ?? const [];

  @override
  Future<List<LedgerEntry>> ledger({required String studentId, required String packageId}) async => ledgerEntries;

  @override
  Future<List<PackageOffer>> offers({bool activeOnly = false}) async =>
      catalog.where((o) => !activeOnly || o.active).toList();

  /// Vue d'ensemble : lignes du serveur, et demandes reçues (alerte, page).
  List<PackageOverviewItem> tracked = [];
  final List<(PackageAlert?, int)> overviews = [];

  @override
  Future<Paged<PackageOverviewItem>> overview({PackageAlert? alert, int page = 0, int size = 20}) async {
    overviews.add((alert, page));
    if (failure != null) throw failure!;
    final matching = tracked.where((i) => alert == null || i.package.alerts.contains(alert)).toList();
    return Paged(items: matching.skip(page * size).take(size).toList(), total: matching.length, page: page, size: size);
  }

  final List<(String?, OfferDraft)> savedOffers = [];

  /// Comme le serveur : deux offres actives d'une catégorie ne portent pas le même nom.
  PackageOffer _saveOffer(String id, OfferDraft d) {
    if (d.active &&
        catalog.any((o) =>
            o.active &&
            o.id != id &&
            o.licenseCategory == d.licenseCategory &&
            o.name.toLowerCase() == d.name.toLowerCase())) {
      throw offerNameTaken;
    }
    return PackageOffer(
        id: id,
        name: d.name,
        licenseCategory: d.licenseCategory,
        drivingMinutes: d.drivingMinutes,
        mockExams: d.mockExams,
        validityDays: d.validityDays,
        active: d.active);
  }

  @override
  Future<PackageOffer> createOffer(OfferDraft draft) async {
    final created = _saveOffer('o-new', draft);
    savedOffers.add((null, draft));
    catalog = [...catalog, created];
    return created;
  }

  @override
  Future<PackageOffer> updateOffer(String offerId, OfferDraft draft) async {
    final updated = _saveOffer(offerId, draft);
    savedOffers.add((offerId, draft));
    catalog = [for (final o in catalog) o.id == offerId ? updated : o];
    return updated;
  }

  @override
  Future<StudentPackage> assign({required String studentId, required String offerId, DateTime? startsOn}) async {
    assignments.add((studentId, offerId, startsOn));
    final created = package(id: 'p-${assignments.length + 10}', studentId: studentId, held: 0, consumed: 0, alerts: {});
    byStudent[studentId] = [created, ...?byStudent[studentId]];
    return created;
  }

  final List<(String, DateTime, String)> extensions = [];

  @override
  Future<StudentPackage> extend({
    required String studentId,
    required String packageId,
    required DateTime newExpiresOn,
    required String reason,
  }) async {
    extensions.add((packageId, newExpiresOn, reason));
    final list = byStudent[studentId]!;
    final p = list.firstWhere((x) => x.id == packageId);
    final updated = package(
        id: p.id,
        studentId: studentId,
        total: p.totalMinutes,
        held: p.heldMinutes,
        consumed: p.consumedMinutes,
        alerts: {},
        expiresOn: newExpiresOn);
    byStudent[studentId] = [for (final x in list) x.id == packageId ? updated : x];
    return updated;
  }

  @override
  Future<StudentPackage> adjust({
    required String studentId,
    required String packageId,
    required int minutes,
    required String reason,
    required String idempotencyKey,
  }) async {
    adjustments.add((minutes: minutes, reason: reason, key: idempotencyKey));
    final failure = nextAdjustFailure;
    nextAdjustFailure = null;
    if (failure != null) throw failure;
    final list = byStudent[studentId]!;
    final p = list.firstWhere((x) => x.id == packageId);
    final updated = package(
        id: p.id, studentId: studentId, total: p.totalMinutes + minutes, held: p.heldMinutes, consumed: p.consumedMinutes);
    byStudent[studentId] = [for (final x in list) x.id == packageId ? updated : x];
    return updated;
  }
}

const offerNameTaken = DomainFailure(
  code: 'OFFER_NAME_TAKEN',
  message: 'message du serveur',
  statusCode: 409,
  fields: {'name': 'message du serveur'},
);

PackageOffer offer(String id, String name, {String category = 'B', int minutes = 1200, bool active = true}) =>
    PackageOffer(
        id: id,
        name: name,
        licenseCategory: category,
        drivingMinutes: minutes,
        mockExams: 2,
        validityDays: 180,
        active: active);

const wrongCode = DomainFailure(code: 'INVALID_CODE', message: 'x', statusCode: 400);

class FakeAccounts extends Fake implements AccountAdminRepository {
  List<StudentAccount> students = [];
  final List<StudentSearch> searches = [];
  Object? failure;

  @override
  Future<Paged<StudentAccount>> searchStudents(StudentSearch search) async {
    searches.add(search);
    if (failure != null) throw failure!;
    final text = search.text?.toLowerCase();
    final matching = students
        .where((s) => text == null || s.fullName.toLowerCase().contains(text) || (s.email ?? '').contains(text))
        .where((s) => search.status == null || s.studentStatus == search.status)
        .toList();
    return Paged(
      items: matching.skip(search.page * search.size).take(search.size).toList(),
      total: matching.length,
      page: search.page,
      size: search.size,
    );
  }

  @override
  Future<StudentAccount> student(String id) async {
    if (failure != null) throw failure!;
    return students.firstWhere((s) => s.id == id,
        orElse: () => throw const DomainFailure(code: 'NOT_FOUND', message: 'Élève introuvable.', statusCode: 404));
  }

  final List<(int, StudentChanges)> studentUpdates = [];

  @override
  Future<StudentAccount> updateStudent(String id,
      {required int expectedVersion, required StudentChanges changes}) async {
    _failOnce();
    final current = await student(id);
    if (current.version != expectedVersion) throw stale;
    studentUpdates.add((expectedVersion, changes));
    final updated = StudentAccount(
      id: id,
      firstName: changes.firstName,
      lastName: changes.lastName,
      email: changes.email,
      phone: changes.phone,
      accountStatus: current.accountStatus,
      licenseCategory: changes.licenseCategory,
      studentStatus: changes.studentStatus,
      referentInstructorId: current.referentInstructorId,
      version: current.version + 1,
    );
    students = [for (final s in students) s.id == id ? updated : s];
    return updated;
  }

  final List<(String, String?)> referents = [];

  @override
  Future<StudentAccount> setReferent(String studentId, String? instructorId) async {
    _failOnce();
    referents.add((studentId, instructorId));
    final s = await student(studentId);
    final updated = StudentAccount(
      id: s.id,
      firstName: s.firstName,
      lastName: s.lastName,
      email: s.email,
      phone: s.phone,
      accountStatus: s.accountStatus,
      licenseCategory: s.licenseCategory,
      studentStatus: s.studentStatus,
      referentInstructorId: instructorId,
      version: s.version + 1,
    );
    students = [for (final x in students) x.id == studentId ? updated : x];
    return updated;
  }

  /// Invitations et contacts : « students s-1 confirm phone 123456 »... Le bon code est 123456.
  final List<String> contactActions = [];

  @override
  Future<void> resendInvitation(AccountKind account, String id) async {
    _failOnce();
    contactActions.add('${account.path} $id invite');
  }

  @override
  Future<void> sendContactCode(AccountKind account, String id, ContactKind kind) async {
    _failOnce();
    contactActions.add('${account.path} $id send ${kind.name}');
  }

  @override
  Future<void> confirmContact(AccountKind account, String id, ContactKind kind, String code) async {
    contactActions.add('${account.path} $id confirm ${kind.name} $code');
    if (code != '123456') throw wrongCode;
  }

  @override
  Future<void> cancelContact(AccountKind account, String id, ContactKind kind) async =>
      contactActions.add('${account.path} $id cancel ${kind.name}');

  List<StaffMember> staff = [];
  final List<NewStudent> created = [];

  /// Réponse de l'inscription : par défaut, l'élève est créé et ajouté à la liste.
  Future<StudentAccount> Function(NewStudent s)? onCreate;

  @override
  Future<StudentAccount> createStudent(NewStudent s) async {
    created.add(s);
    if (onCreate != null) return onCreate!(s);
    final account = StudentAccount(
      id: 's-new',
      firstName: s.firstName,
      lastName: s.lastName,
      email: s.email,
      phone: s.phone,
      accountStatus: AccountStatus.pending,
      invitedAt: DateTime(2027, 1, 2, 9, 30),
      licenseCategory: s.licenseCategory,
      studentStatus: StudentStatus.active,
      referentInstructorId: s.referentInstructorId,
      version: 0,
    );
    students = [...students, account];
    return account;
  }

  @override
  Future<Paged<StaffMember>> searchStaff({UserRole? role, String? text, int page = 0, int size = 20}) async {
    final items = staff.where((m) => role == null || m.role == role).toList();
    return Paged(items: items, total: items.length, page: page, size: size);
  }

  // ---- Administration du personnel ----

  final List<NewStaffMember> createdStaff = [];
  final List<(String, AccountStatus)> statusChanges = [];

  /// Échec à renvoyer au prochain enregistrement (puis effacé).
  Object? nextFailure;

  void _failOnce() {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
  }

  StaffMember _save(String id, StaffMember Function(StaffMember m) change) {
    final updated = change(staff.firstWhere((m) => m.id == id));
    staff = [for (final m in staff) m.id == id ? updated : m];
    return updated;
  }

  @override
  Future<StaffMember> staffMember(String id) async => staff.firstWhere((m) => m.id == id);

  @override
  Future<StaffMember> createStaff(NewStaffMember n) async {
    _failOnce();
    createdStaff.add(n);
    final created = staffMemberOf('i-new', n.firstName, n.lastName, role: n.role, categories: n.categories.toList());
    staff = [...staff, created];
    return created;
  }

  @override
  Future<StaffMember> updateStaff(String id, {required int expectedVersion, required StaffChanges changes}) async {
    _failOnce();
    return _save(id, (m) {
      if (m.version != expectedVersion) throw stale;
      return staffMemberOf(id, changes.firstName, changes.lastName,
          role: m.role, email: changes.email, phone: changes.phone, categories: m.categories, version: m.version + 1);
    });
  }

  @override
  Future<StaffMember> setCategories(String id, {required int expectedVersion, required Set<String> categories}) async =>
      _save(id, (m) {
        if (m.version != expectedVersion) throw stale;
        return staffMemberOf(id, m.firstName, m.lastName,
            role: m.role,
            email: m.email,
            phone: m.phone,
            categories: categories.toList()..sort(),
            version: m.version + 1);
      });

  @override
  Future<void> setAccountStatus(String userId, AccountStatus status) async {
    _failOnce();
    statusChanges.add((userId, status));
    if (staff.any((m) => m.id == userId)) {
      _save(
          userId,
          (m) => staffMemberOf(userId, m.firstName, m.lastName,
              role: m.role, categories: m.categories, status: status, version: m.version + 1));
    }
  }
}

const stale = DomainFailure(code: 'STALE_VERSION', message: 'périmé', statusCode: 409);

StaffMember staffMemberOf(String id, String first, String last,
        {UserRole role = UserRole.instructor,
        String? email,
        String? phone,
        List<String> categories = const [],
        AccountStatus status = AccountStatus.active,
        int version = 1}) =>
    StaffMember(
        id: id,
        role: role,
        firstName: first,
        lastName: last,
        email: email ?? '${first.toLowerCase()}@exemple.ma',
        phone: phone,
        accountStatus: status,
        categories: categories,
        version: version);

const offeredByDefault = [
  LicenseCategory(code: 'A', label: 'Moto'),
  LicenseCategory(code: 'B', label: 'Voiture'),
  LicenseCategory(code: 'C', label: 'Poids lourd'),
];

/// Profil de l'utilisateur connecté, avec version et verrou de catégorie comme le serveur.
class FakeAuth extends Fake implements AuthRepository {
  List<LicenseCategory> offered = offeredByDefault;

  @override
  Future<List<LicenseCategory>> offeredCategories() async => offered;

  late MyProfile profile;
  final List<({String first, String last, String email, String phone, String? category})> updates = [];

  /// Preuve d'identité jointe à chaque envoi du profil.
  final List<({String? password, String? google})> proofs = [];

  /// Actions sur mes contacts en attente : « confirm email 123456 »... Le bon code est 123456.
  final List<String> contactActions = [];

  @override
  Future<void> sendContactCode(ContactKind kind) async {
    _failOnce();
    contactActions.add('send ${kind.name}');
  }

  @override
  Future<void> confirmContact(ContactKind kind, String code) async {
    contactActions.add('confirm ${kind.name} $code');
    if (code != '123456') throw wrongCode;
    final p = profile;
    set(
        role: p.role,
        email: kind == ContactKind.email ? p.pending.email : p.email,
        phone: kind == ContactKind.phone ? p.pending.phone : p.phone,
        version: p.version + 1);
  }

  @override
  Future<void> cancelContact(ContactKind kind) async {
    contactActions.add('cancel ${kind.name}');
    set(role: profile.role, email: profile.email, phone: profile.phone, version: profile.version);
  }

  void _failOnce() {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
  }
  Object? nextFailure;

  void set({
    UserRole role = UserRole.student,
    String first = 'Salma',
    String last = 'Berrada',
    String? email = 'salma@exemple.ma',
    String? phone = '+212612345678',
    String category = 'B',
    bool locked = false,
    String? photoPath,
    int version = 1,
    PendingContacts pending = PendingContacts.none,
    bool hasPassword = true,
  }) =>
      profile = MyProfile(
        id: 'u-1',
        role: role,
        firstName: first,
        lastName: last,
        email: email,
        phone: phone,
        version: version,
        student: role == UserRole.student
            ? StudentInfo(
                licenseCategory: category,
                status: StudentStatus.active,
                referentInstructorId: null,
                licenseCategoryLocked: locked)
            : null,
        photoPath: photoPath,
        pending: pending,
        hasPassword: hasPassword,
      );

  @override
  Future<MyProfile> myProfile() async => profile;

  final List<(String, String)> passwordChanges = [];
  int logouts = 0;

  @override
  Future<void> changePassword({required String currentPassword, required String newPassword}) async {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
    passwordChanges.add((currentPassword, newPassword));
  }

  @override
  Future<void> logout() async => logouts++;

  @override
  Future<MyProfile> updateMyProfile({
    required int expectedVersion,
    required String firstName,
    required String lastName,
    required String email,
    required String phone,
    String? licenseCategory,
    String? currentPassword,
    String? googleIdToken,
  }) async {
    proofs.add((password: currentPassword, google: googleIdToken));
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
    if (expectedVersion != profile.version) throw stale;
    updates.add((first: firstName, last: lastName, email: email, phone: phone, category: licenseCategory));
    set(
        role: profile.role,
        first: firstName,
        last: lastName,
        // Comme le serveur : un nouveau contact attend sa confirmation, un contact vidé est retiré.
        email: email.isEmpty ? null : profile.email,
        phone: phone.isEmpty ? null : profile.phone,
        pending: PendingContacts(
          email: email.isEmpty || email == profile.email ? profile.pending.email : email,
          phone: phone.isEmpty || phone == profile.phone ? profile.pending.phone : phone,
        ),
        category: licenseCategory ?? profile.student?.licenseCategory ?? 'B',
        photoPath: profile.photoPath,
        hasPassword: profile.hasPassword,
        version: profile.version + 1);
    return profile;
  }
}

class FakeSettings extends Fake implements SettingsRepository {
  List<ManagedCategory> categories = const [
    ManagedCategory(code: 'B', label: 'Voiture', active: true),
    ManagedCategory(code: 'E', label: 'Remorque', active: false),
  ];

  @override
  Future<List<ManagedCategory>> licenseCategories() async => categories;

  @override
  Future<List<ManagedCategory>> setCategoryActive(String code, bool active) async {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
    return categories = [
      for (final c in categories) c.code == code ? ManagedCategory(code: code, label: c.label, active: active) : c,
    ];
  }

  /// Matrice du serveur, et changements demandés.
  Map<UserRole, Set<AdminPermission>> rights = {
    for (final r in const [UserRole.admin, UserRole.secretary, UserRole.instructor])
      r: {...AdminPermission.defaultsOf(r)},
  };
  final List<(UserRole, AdminPermission, bool)> rightChanges = [];

  @override
  Future<List<RoleRights>> roles() async => [
        for (final MapEntry(key: role, value: granted) in rights.entries)
          RoleRights(
            role: role,
            granted: {...granted},
            locked: role == UserRole.admin ? {AdminPermission.staffManage, AdminPermission.settingsEdit} : {},
          ),
      ];

  @override
  Future<List<RoleRights>> setPermission(UserRole role, AdminPermission permission, bool granted) async {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
    rightChanges.add((role, permission, granted));
    granted ? rights[role]!.add(permission) : rights[role]!.remove(permission);
    return roles();
  }

  SchoolSettings current = SchoolSettings(
    name: 'Auto-école Atlas',
    address: 'Rabat',
    phone: '+212537000000',
    email: 'contact@atlas.ma',
    openingHours: const {
      1: [TimeRange(ClockTime(8, 0), ClockTime(12, 0)), TimeRange(ClockTime(14, 0), ClockTime(18, 0))],
    },
    documentTypes: [
      for (final t in DocumentType.values)
        DocumentTypeInfo(type: t, label: t.name, canExpire: t.canExpire, required: t == DocumentType.nationalId),
    ],
    lowBalanceMinutes: 120,
    expiringWithinDays: 15,
    meetingPoints: const [MeetingPoint(id: 'p-1', name: 'Gare', latitude: 33.59, longitude: -7.61)],
    reminderDays: const [0, 3, 7],
    updatedAt: null,
    version: 4,
  );
  final List<(SettingsChanges, int)> updates = [];
  Object? nextFailure;

  @override
  Future<SchoolSettings> settings() async => current;

  @override
  Future<SchoolSettings> updateSettings(SettingsChanges changes, {required int expectedVersion}) async {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
    updates.add((changes, expectedVersion));
    return current;
  }
}

ErasureRequestItem erasure(String id, String first, String last) => ErasureRequestItem(
      request: ErasureRequest(
        id: id,
        userId: 's-$id',
        status: ErasureStatus.requested,
        reason: 'déménagement',
        requestedAt: DateTime(2026, 12, 17, 10),
        decidedAt: null,
        decisionReason: null,
        version: 2,
      ),
      firstName: first,
      lastName: last,
      contact: '${first.toLowerCase()}@exemple.ma',
    );

class FakePrivacy extends Fake implements PrivacyRepository {
  List<ErasureRequestItem> pending = [];
  final Map<String, Map<String, List<String>>> blockers = {};
  final List<String> approved = [];
  final List<(String, String)> rejected = [];
  Object? nextFailure;

  @override
  Future<Paged<ErasureRequestItem>> erasureRequests(
          {ErasureStatus status = ErasureStatus.requested, int page = 0, int size = 20}) async =>
      Paged(items: pending.skip(page * size).take(size).toList(), total: pending.length, page: page, size: size);

  @override
  Future<ErasureReview> erasureReview(String id) async =>
      ErasureReview(item: pending.firstWhere((i) => i.request.id == id), blockers: blockers[id] ?? const {});

  ErasureRequest _close(ErasureRequest r) {
    final failure = nextFailure;
    nextFailure = null;
    if (failure != null) throw failure;
    pending = pending.where((i) => i.request.id != r.id).toList();
    return r;
  }

  @override
  Future<ErasureRequest> approveErasure(ErasureRequest r) async {
    _close(r);
    approved.add(r.id);
    return r;
  }

  @override
  Future<ErasureRequest> rejectErasure(ErasureRequest r, {required String reason}) async {
    _close(r);
    rejected.add((r.id, reason));
    return r;
  }
}

/// Capteur simulé : [accept] décide de la réponse ; [prompts] garde les demandes.
class FakeAuthenticator implements BiometricAuthenticator {
  FakeAuthenticator({this.available = true, this.accept = true});
  bool available, accept;
  final List<BiometricPrompt> prompts = [];

  @override
  Future<bool> isAvailable() async => available;

  @override
  Future<bool> authenticate(BiometricPrompt prompt) async {
    prompts.add(prompt);
    return accept;
  }
}

StaffMember instructor(String id, String first, String last) => StaffMember(
      id: id,
      role: UserRole.instructor,
      firstName: first,
      lastName: last,
      email: null,
      phone: null,
      accountStatus: AccountStatus.active,
      categories: const ['B'],
      version: 1,
    );

StudentDocument document(String id, DocumentType type, String label, DocumentStatus status, {String? reason}) =>
    StudentDocument(
      id: id,
      type: type,
      typeLabel: label,
      status: status,
      expiresOn: null,
      fileName: '$id.pdf',
      contentType: 'application/pdf',
      sizeBytes: 200 * 1024,
      uploadedAt: DateTime(2026, 12, 1),
      reviewedAt: null,
      rejectionReason: reason,
      downloadPath: '/api/v1/admin/students/s-1/documents/$id/file',
      version: 1,
    );

class FakeDossiers extends Fake implements DossierRepository {
  final Map<String, Dossier> dossiers = {};
  final List<(String, ReviewDecision, String?)> reviews = [];
  int opened = 0;

  @override
  Future<Dossier> studentDossier(String studentId) async {
    opened++;
    return dossiers[studentId] ?? Dossier(studentId: studentId, complete: false, checklist: const [], documents: const []);
  }

  @override
  Future<StudentDocument> review(String studentId, StudentDocument document,
      {required ReviewDecision decision, String? reason, DateTime? expiresOn}) async {
    reviews.add((document.id, decision, reason));
    final current = dossiers[studentId]!;
    final updated = document.copyWithStatus(
        decision == ReviewDecision.validated ? DocumentStatus.validated : DocumentStatus.rejected, reason);
    dossiers[studentId] = Dossier(
      studentId: studentId,
      complete: current.complete,
      checklist: current.checklist,
      documents: [for (final d in current.documents) d.id == document.id ? updated : d],
    );
    return updated;
  }

  final List<(String, DocumentType, LocalFile, DateTime?)> uploads = [];
  final List<String> downloads = [];

  @override
  Future<StudentDocument> uploadForStudent(String studentId, DocumentType type, LocalFile file,
      {DateTime? expiresOn}) async {
    uploads.add((studentId, type, file, expiresOn));
    final current = dossiers[studentId] ??
        Dossier(studentId: studentId, complete: false, checklist: const [], documents: const []);
    final created = document('d-up${uploads.length}', type, 'Pièce envoyée ${uploads.length}', DocumentStatus.pending);
    dossiers[studentId] = Dossier(
      studentId: studentId,
      complete: current.complete,
      checklist: [
        for (final i in current.checklist)
          i.type == type
              ? ChecklistItem(
                  type: i.type, label: i.label, required: i.required, status: ChecklistStatus.pending, documentId: created.id)
              : i,
      ],
      documents: [...current.documents, created],
    );
    return created;
  }

  @override
  Future<DownloadedFile> download(String downloadPath) async {
    downloads.add(downloadPath);
    return DownloadedFile(fileName: 'cin.pdf', contentType: 'application/pdf', bytes: Uint8List.fromList([1, 2, 3]));
  }

  // ---- Photo de profil ----

  final List<LocalFile> photos = [];
  int photosRemoved = 0;

  @override
  Future<void> setMyPhoto(LocalFile file) async => photos.add(file);

  @override
  Future<void> removeMyPhoto() async => photosRemoved++;

  @override
  Future<DownloadedFile> photo(String userId) async =>
      DownloadedFile(fileName: 'photo', contentType: 'image/png', bytes: Uint8List.fromList([1]));
}

/// Appareil simulé : fichier « photographié » et applications d'ouverture.
class FakeDevice implements DocumentPicker, DocumentFiles {
  LocalFile? next = LocalFile(name: 'cin.jpg', contentType: 'image/jpeg', bytes: Uint8List(1024));
  final List<PickSource> picks = [];
  final List<String> saved = [], opened = [], shared = [];
  bool canOpen = true;

  @override
  Future<LocalFile?> pick(PickSource source, {bool portrait = false}) async {
    picks.add(source);
    return next;
  }

  @override
  Future<String> save(DownloadedFile file) async {
    saved.add(file.fileName);
    return '/tmp/${file.fileName}';
  }

  @override
  Future<bool> open(String handle, String contentType) async {
    if (canOpen) opened.add(handle);
    return canOpen;
  }

  @override
  Future<void> share(String handle, DownloadedFile file) async => shared.add(handle);
}

extension on StudentDocument {
  StudentDocument copyWithStatus(DocumentStatus status, String? reason) => StudentDocument(
        id: id,
        type: type,
        typeLabel: typeLabel,
        status: status,
        expiresOn: expiresOn,
        fileName: fileName,
        contentType: contentType,
        sizeBytes: sizeBytes,
        uploadedAt: uploadedAt,
        reviewedAt: DateTime(2026, 12, 20),
        rejectionReason: reason,
        downloadPath: downloadPath,
        version: version + 1,
      );
}

class FakeAudit extends Fake implements AuditRepository {
  List<AuditRecord> records = [];
  final List<AuditFilter> searches = [];

  @override
  Future<Paged<AuditRecord>> search(AuditFilter f) async {
    searches.add(f);
    final matching = records
        .where((r) => f.module == null || r.module == f.module)
        .where((r) => f.action == null || r.action == f.action)
        .where((r) => f.entityId == null || r.entityId == f.entityId)
        .where((r) => f.from == null || !r.occurredAt.isBefore(f.from!))
        .where((r) => f.to == null || !r.occurredAt.isAfter(f.to!))
        .toList();
    return Paged(
      items: matching.skip(f.page * f.size).take(f.size).toList(),
      total: matching.length,
      page: f.page,
      size: f.size,
    );
  }

  @override
  Future<AuditFacets> facets() async => AuditFacets(
        modules: {for (final r in records) r.module}.toList(),
        actions: {for (final r in records) r.action}.toList(),
        entityTypes: {for (final r in records) if (r.entityType != null) r.entityType!}.toList(),
      );
}

AuditRecord auditRecord(String id, String module, String action, DateTime at, {String? entityId, Object? newValues}) =>
    AuditRecord(
      id: id,
      occurredAt: at,
      actor: const AuditActor(id: 'u-9', name: 'Nora Admin', email: null, role: 'ADMIN'),
      actorIp: '10.0.0.2',
      module: module,
      action: action,
      entityType: entityId == null ? null : 'STUDENT',
      entityId: entityId,
      oldValues: null,
      newValues: newValues,
    );

class M1Fixture {
  M1Fixture({this.role = UserRole.student, this.permissions});
  final UserRole role;

  /// Droits de la session ; null : ceux d'origine du rôle.
  final Set<AdminPermission>? permissions;
  final packages = FakePackages();
  final accounts = FakeAccounts();
  final dossiers = FakeDossiers();
  final audit = FakeAudit();
  final device = FakeDevice();
  late final auth = FakeAuth()..set(role: role);
  final settings = FakeSettings();
  final privacy = FakePrivacy();
  final google = FakeGoogleIdentity();
  final authenticator = FakeAuthenticator();
  final biometricPreferences = InMemoryBiometricPreferences();
  late final biometrics = BiometricController(
    authenticator: authenticator,
    preferences: biometricPreferences,
    refresh: () async => null,
  );

  late final dependencies = M1Dependencies(
    role: role,
    permissions: permissions,
    userId: 'u-1',
    displayName: 'Salma Berrada',
    auth: auth,
    biometrics: biometrics,
    settings: settings,
    privacy: privacy,
    packages: packages,
    accounts: accounts,
    dossiers: dossiers,
    audit: audit,
    picker: device,
    files: device,
    google: google,
  );

  /// Application minimale : portée M1 et routes nommées gardées, comme l'app commune.
  /// Traductions de l'application commune (AppStrings), en français par défaut.
  Widget app(String initialRoute, {Locale locale = const Locale('fr'), ThemeData? theme}) => MaterialApp(
        theme: theme,
        initialRoute: initialRoute,
        locale: locale,
        supportedLocales: AppStrings.supported,
        localizationsDelegates: const [AppStrings.delegate, ...GlobalMaterialLocalizations.delegates],
        builder: (context, child) => M1Scope(dependencies: dependencies, child: child!),
        onGenerateRoute: (settings) =>
            m1Route(settings, dependencies) ??
            MaterialPageRoute<void>(settings: settings, builder: (_) => const Scaffold(body: Text('accueil'))),
      );
}

const networkDown = DomainFailure.network('hors ligne');
