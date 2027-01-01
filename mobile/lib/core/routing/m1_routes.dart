import 'package:material_ui/material_ui.dart';

import '../config/m1_dependencies.dart';
import '../localization/app_strings.dart';
import '../../features/administration/domain/entities/audit.dart';
import '../../features/administration/presentation/pages/audit_log_page.dart';
import '../../features/administration/presentation/pages/erasure_requests_page.dart';
import '../../features/administration/presentation/pages/my_profile_page.dart';
import '../../features/administration/presentation/pages/role_permissions_page.dart';
import '../../features/administration/presentation/pages/school_settings_page.dart';
import '../../features/administration/presentation/pages/staff_create_page.dart';
import '../../features/administration/presentation/pages/staff_detail_page.dart';
import '../../features/administration/presentation/pages/staff_list_page.dart';
import '../../features/administration/presentation/pages/student_create_page.dart';
import '../../features/administration/presentation/pages/student_detail_page.dart';
import '../../features/administration/presentation/pages/student_edit_page.dart';
import '../../features/administration/presentation/pages/student_list_page.dart';
import '../../features/auth/domain/entities/admin_permission.dart';
import '../../features/auth/domain/entities/user_role.dart';
import '../../features/auth/presentation/pages/change_password_page.dart';
import '../../features/auth/presentation/widgets/m1_widgets.dart';
import '../../features/packages/presentation/pages/my_ledger_page.dart';
import '../../features/packages/presentation/pages/my_package_page.dart';
import '../../features/packages/presentation/pages/offer_form_page.dart';
import '../../features/packages/presentation/pages/offer_list_page.dart';
import '../../features/packages/presentation/pages/package_overview_page.dart';
import '../../features/packages/presentation/pages/student_package_page.dart';

/// Routes nommées des écrans de M1, même principe que [planningPaths] : chaque chemin
/// déclare qui peut l'ouvrir, et la garde refuse avant de construire la page. L'administration suit
/// les droits du rôle, comme les règles du serveur (`SecurityConfig`).
const m1Paths = <String, M1Guard>{
  '/packages/mine': _studentOnly,
  '/packages/mine/ledger': _studentOnly,
  '/admin/students': _readStudents,
  '/admin/students/new': _manageStudents,
  '/admin/packages': _readPackages,
  '/admin/audit': _audit,
  '/admin/staff': _manageStaff,
  '/admin/staff/new': _manageStaff,
  '/admin/offers': _manageOffers,
  '/admin/offers/new': _manageOffers,
  '/admin/settings': _editSettings,
  '/admin/erasure-requests': _erasure,
  '/admin/roles': _adminOnly,
  '/profile': _everyone,
  '/profile/password': _everyone,
};

typedef M1Guard = bool Function(UserRole role, Set<AdminPermission> permissions);

bool _everyone(UserRole role, Set<AdminPermission> p) => true;
bool _studentOnly(UserRole role, Set<AdminPermission> p) => role == UserRole.student;

/// Distribuer les droits reste lié au rôle, sans droit dédié.
bool _adminOnly(UserRole role, Set<AdminPermission> p) => role == UserRole.admin;
bool _readStudents(UserRole role, Set<AdminPermission> p) =>
    p.contains(AdminPermission.studentRead) || p.contains(AdminPermission.studentManage);
bool _manageStudents(UserRole role, Set<AdminPermission> p) => p.contains(AdminPermission.studentManage);
bool _readPackages(UserRole role, Set<AdminPermission> p) =>
    p.contains(AdminPermission.packageRead) || p.contains(AdminPermission.packageAdjust);

/// La fiche forfait affiche aussi l'élève.
bool _studentPackage(UserRole role, Set<AdminPermission> p) => _readPackages(role, p) && _readStudents(role, p);
bool _audit(UserRole role, Set<AdminPermission> p) => p.contains(AdminPermission.auditRead);
bool _manageStaff(UserRole role, Set<AdminPermission> p) => p.contains(AdminPermission.staffManage);
bool _manageOffers(UserRole role, Set<AdminPermission> p) => p.contains(AdminPermission.offerManage);
bool _editSettings(UserRole role, Set<AdminPermission> p) => p.contains(AdminPermission.settingsEdit);
bool _erasure(UserRole role, Set<AdminPermission> p) => p.contains(AdminPermission.erasureManage);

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

/// [permissions] : droits de la session ; par défaut, ceux d'origine du rôle.
bool m1RouteAllowed(UserRole? role, String path, [Set<AdminPermission>? permissions]) {
  if (role == null) return false;
  final guard = m1Paths[path] ??
      switch (path) {
        _ when _studentPath.hasMatch(path) => _readStudents,
        _ when _studentEditPath.hasMatch(path) => _manageStudents,
        _ when _studentPackagePath.hasMatch(path) => _studentPackage,
        _ when _staffPath.hasMatch(path) => _manageStaff,
        _ when _offerPath.hasMatch(path) => _manageOffers,
        _ => null,
      };
  return guard != null && guard(role, permissions ?? AdminPermission.defaultsOf(role));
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
  '/admin/roles',
  '/profile',
];

/// Chemins à proposer dans le menu, pour le rôle connecté et ses droits uniquement.
List<String> m1MenuPaths(UserRole? role, [Set<AdminPermission>? permissions]) => [
      for (final path in _menu)
        if (m1RouteAllowed(role, path, permissions)) path,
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
      '/admin/roles' => 'm1.route.roles',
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
      '/admin/roles' => const RolePermissionsPage(),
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
  if (!m1RouteAllowed(dependencies?.role, path, dependencies?.permissions)) {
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
      appBar: AppBar(title: FittedLabel(context.t(m1RouteTitle(path)))),
      body: SafeArea(child: m1RoutePage(path, settings.arguments)),
    ),
  );
}
