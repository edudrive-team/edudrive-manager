import 'package:edudrive_mobile/core/config/m1_dependencies.dart';
import 'package:edudrive_mobile/core/routing/m1_routes.dart';
import 'package:edudrive_mobile/features/administration/domain/entities/accounts.dart';
import 'package:edudrive_mobile/features/administration/domain/repositories/administration_repositories.dart';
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
}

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
}

class FakeDossiers extends Fake implements DossierRepository {}

class FakeAudit extends Fake implements AuditRepository {}

class M1Fixture {
  M1Fixture({this.role = UserRole.student});
  final UserRole role;
  final packages = FakePackages();
  final accounts = FakeAccounts();
  final dossiers = FakeDossiers();
  final audit = FakeAudit();

  late final dependencies = M1Dependencies(
    role: role,
    userId: 'u-1',
    displayName: 'Salma Berrada',
    packages: packages,
    accounts: accounts,
    dossiers: dossiers,
    audit: audit,
  );

  /// Application minimale : portée M1 et routes nommées gardées, comme l'app commune.
  Widget app(String initialRoute) => MaterialApp(
        initialRoute: initialRoute,
        builder: (context, child) => M1Scope(dependencies: dependencies, child: child!),
        onGenerateRoute: (settings) =>
            m1Route(settings, dependencies) ??
            MaterialPageRoute<void>(settings: settings, builder: (_) => const Scaffold(body: Text('accueil'))),
      );
}

const networkDown = DomainFailure.network('hors ligne');
