import 'package:edudrive_mobile/core/config/m1_dependencies.dart';
import 'package:edudrive_mobile/core/localization/app_strings.dart';
import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/audit.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/documents.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/administration_repositories.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/document_files.dart';
import 'dart:typed_data';

import 'package:edudrive_mobile/features/auth/domain/entities/failure.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/paged.dart';
import 'package:edudrive_mobile/features/auth/domain/entities/user_role.dart';
import 'package:edudrive_mobile/features/packages/domain/entities/package_entities.dart';
import 'package:edudrive_mobile/features/packages/domain/repositories/package_repository.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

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

PackageOffer offer(String id, String name, {String category = 'B', int minutes = 1200, bool active = true}) =>
    PackageOffer(
        id: id,
        name: name,
        licenseCategory: category,
        drivingMinutes: minutes,
        mockExams: 2,
        validityDays: 180,
        active: active);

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
      accountStatus: AccountStatus.active,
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
}

/// Appareil simulé : fichier « photographié » et applications d'ouverture.
class FakeDevice implements DocumentPicker, DocumentFiles {
  LocalFile? next = LocalFile(name: 'cin.jpg', contentType: 'image/jpeg', bytes: Uint8List(1024));
  final List<PickSource> picks = [];
  final List<String> saved = [], opened = [], shared = [];
  bool canOpen = true;

  @override
  Future<LocalFile?> pick(PickSource source) async {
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
  M1Fixture({this.role = UserRole.student});
  final UserRole role;
  final packages = FakePackages();
  final accounts = FakeAccounts();
  final dossiers = FakeDossiers();
  final audit = FakeAudit();
  final device = FakeDevice();

  late final dependencies = M1Dependencies(
    role: role,
    userId: 'u-1',
    displayName: 'Salma Berrada',
    packages: packages,
    accounts: accounts,
    dossiers: dossiers,
    audit: audit,
    picker: device,
    files: device,
  );

  /// Application minimale : portée M1 et routes nommées gardées, comme l'app commune.
  /// Traductions de l'application commune (AppStrings), en français par défaut.
  Widget app(String initialRoute, {Locale locale = const Locale('fr')}) => MaterialApp(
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
