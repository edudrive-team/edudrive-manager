import 'package:material_ui/material_ui.dart';

import '../config/m1_dependencies.dart';
import '../localization/app_strings.dart';
import '../../features/administration/domain/entities/audit.dart';
import '../../features/administration/presentation/pages/audit_log_page.dart';
import '../../features/administration/presentation/pages/erasure_requests_page.dart';
import '../../features/administration/presentation/pages/my_profile_page.dart';
import '../../features/administration/presentation/pages/school_settings_page.dart';
import '../../features/administration/presentation/pages/staff_create_page.dart';
import '../../features/administration/presentation/pages/staff_detail_page.dart';
import '../../features/administration/presentation/pages/staff_list_page.dart';
import '../../features/administration/presentation/pages/student_create_page.dart';
import '../../features/administration/presentation/pages/student_detail_page.dart';
import '../../features/administration/presentation/pages/student_edit_page.dart';
import '../../features/administration/presentation/pages/student_list_page.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/auth/presentation/pages/change_password_page.dart';
import '../../features/packages/presentation/pages/my_ledger_page.dart';
import '../../features/packages/presentation/pages/my_package_page.dart';
import '../../features/packages/presentation/pages/offer_form_page.dart';
import '../../features/packages/presentation/pages/offer_list_page.dart';
import '../../features/packages/presentation/pages/package_overview_page.dart';
import '../../features/packages/presentation/pages/student_package_page.dart';

/// Routes nommées des écrans de M1, même principe que [planningPaths] : chaque chemin
/// déclare qui peut l'ouvrir, et la garde refuse avant de construire la page. M1 raisonne
/// par rôle, comme les règles du serveur (`SecurityConfig`).
const m1Paths = <String, Set<UserRole>>{
  '/packages/mine': {UserRole.student},
  '/packages/mine/ledger': {UserRole.student},
  '/admin/students': _backOffice,
  '/admin/students/new': _backOffice,
  '/admin/packages': _backOffice,
  '/admin/audit': _adminOnly,
  '/admin/staff': _adminOnly,
  '/admin/staff/new': _adminOnly,
  '/admin/offers': _adminOnly,
  '/admin/offers/new': _adminOnly,
  '/admin/settings': _adminOnly,
  '/admin/erasure-requests': _adminOnly,
  '/profile': _everyone,
  '/profile/password': _everyone,
};

const _everyone = {UserRole.student, UserRole.instructor, UserRole.secretary, UserRole.admin};

const _adminOnly = {UserRole.admin};

const _backOffice = {UserRole.secretary, UserRole.admin};

/// Fiche d'un élève : `/admin/students/<id>` ; sa modification : `.../edit` ; son forfait : `.../package`.
final _studentPath = RegExp(r'^/admin/students/([^/]+)$');
final _studentEditPath = RegExp(r'^/admin/students/([^/]+)/edit$');
final _studentPackagePath = RegExp(r'^/admin/students/([^/]+)/package$');

/// Fiche d'un membre du personnel : `/admin/staff/<id>`.
final _staffPath = RegExp(r'^/admin/staff/([^/]+)$');

/// Offre du catalogue : `/admin/offers/<id>`.
final _offerPath = RegExp(r'^/admin/offers/([^/]+)$');

bool isM1Path(String path) =>
    m1Paths.containsKey(path) ||
    _studentPath.hasMatch(path) ||
    _studentEditPath.hasMatch(path) ||
    _studentPackagePath.hasMatch(path) ||
    _staffPath.hasMatch(path) ||
    _offerPath.hasMatch(path);

bool m1RouteAllowed(UserRole? role, String path) {
  if (role == null) return false;
  final declared = m1Paths[path];
  if (declared != null) return declared.contains(role);
  if (_studentPath.hasMatch(path) || _studentEditPath.hasMatch(path) || _studentPackagePath.hasMatch(path)) {
    return _backOffice.contains(role);
  }
  if (_staffPath.hasMatch(path) || _offerPath.hasMatch(path)) return _adminOnly.contains(role);
  return false;
}

/// Écrans de premier niveau, proposés dans le menu ; les autres s'ouvrent depuis eux.
const _menu = [
  '/packages/mine',
  '/admin/students',
  '/admin/packages',
  '/admin/staff',
  '/admin/offers',
  '/admin/settings',
  '/admin/erasure-requests',
  '/admin/audit',
  '/profile',
];

/// Chemins à proposer dans le menu, pour le rôle connecté uniquement.
List<String> m1MenuPaths(UserRole? role) => [
      for (final path in _menu)
        if (m1RouteAllowed(role, path)) path,
    ];

/// Clé de traduction du titre (lue avec `context.t`).
String m1RouteTitle(String path) => switch (path) {
      '/packages/mine' => 'm1.route.myPackage',
      '/packages/mine/ledger' => 'm1.route.myLedger',
      '/admin/students' => 'm1.route.students',
      '/admin/students/new' => 'm1.route.newStudent',
      '/admin/packages' => 'm1.route.packages',
      '/admin/audit' => 'm1.route.audit',
      '/admin/staff' => 'm1.route.staff',
      '/admin/staff/new' => 'm1.route.newStaff',
      '/admin/offers' => 'm1.route.offers',
      '/admin/offers/new' => 'm1.route.newOffer',
      '/admin/settings' => 'm1.route.settings',
      '/admin/erasure-requests' => 'm1.route.erasure',
      '/profile' => 'm1.route.profile',
      '/profile/password' => 'm1.route.changePassword',
      _ when _studentPath.hasMatch(path) => 'm1.route.student',
      _ when _studentEditPath.hasMatch(path) => 'm1.route.editStudent',
      _ when _studentPackagePath.hasMatch(path) => 'm1.route.studentPackage',
      _ when _staffPath.hasMatch(path) => 'm1.route.staffMember',
      _ when _offerPath.hasMatch(path) => 'm1.route.offer',
      _ => 'appName',
    };

Widget m1RoutePage(String path, Object? arguments) => switch (path) {
      '/packages/mine' => const MyPackagePage(),
      '/packages/mine/ledger' => const MyLedgerPage(),
      '/admin/students' => const StudentListPage(),
      '/admin/students/new' => const StudentCreatePage(),
      '/admin/staff' => const StaffListPage(),
      '/admin/staff/new' => const StaffCreatePage(),
      '/admin/offers' => const OfferListPage(),
      '/admin/offers/new' => const OfferFormPage(),
      '/admin/settings' => const SchoolSettingsPage(),
      '/admin/erasure-requests' => const ErasureRequestsPage(),
      '/admin/packages' => const PackageOverviewPage(),
      '/profile' => const MyProfilePage(),
      '/profile/password' => const ChangePasswordPage(),
      '/admin/audit' => AuditLogPage(initial: arguments is AuditFilter ? arguments : const AuditFilter()),
      _ when _studentPath.hasMatch(path) => StudentDetailPage(studentId: _studentPath.firstMatch(path)!.group(1)!),
      _ when _studentEditPath.hasMatch(path) => StudentEditPage(studentId: _studentEditPath.firstMatch(path)!.group(1)!),
      _ when _studentPackagePath.hasMatch(path) =>
        StudentPackagePage(studentId: _studentPackagePath.firstMatch(path)!.group(1)!),
      _ when _staffPath.hasMatch(path) => StaffDetailPage(staffId: _staffPath.firstMatch(path)!.group(1)!),
      _ when _offerPath.hasMatch(path) => OfferFormPage(offerId: _offerPath.firstMatch(path)!.group(1)!),
      _ => const SizedBox.shrink(),
    };

/// Construit la route, ou null si le chemin n'est pas à M1 (l'appelant essaie alors M2).
Route<void>? m1Route(RouteSettings settings, M1Dependencies? dependencies) {
  final path = settings.name ?? '';
  if (!isM1Path(path)) return null;
  if (!m1RouteAllowed(dependencies?.role, path)) {
    return MaterialPageRoute<void>(
      settings: settings,
      builder: (context) => Scaffold(
        appBar: AppBar(title: Text(context.t('m1.route.denied'))),
        body: Center(
          child: Padding(
            padding: const EdgeInsets.all(24),
            child: Text(context.t('m1.route.deniedMessage'), textAlign: TextAlign.center),
          ),
        ),
      ),
    );
  }
  return MaterialPageRoute<void>(
    settings: settings,
    builder: (context) => Scaffold(
      appBar: AppBar(title: Text(context.t(m1RouteTitle(path)))),
      body: SafeArea(child: m1RoutePage(path, settings.arguments)),
    ),
  );
}
