import 'user_role.dart';

/// Droits d'administration accordés aux rôles par le serveur (cahier §3.4.1). Un droit de
/// modification permet aussi la lecture correspondante.
enum AdminPermission {
  studentRead('STUDENT_READ'),
  studentManage('STUDENT_MANAGE'),
  packageRead('PACKAGE_READ'),
  packageAdjust('PACKAGE_ADJUST'),
  offerManage('OFFER_MANAGE'),
  staffRead('STAFF_READ'),
  staffManage('STAFF_MANAGE'),
  accountManage('ACCOUNT_MANAGE'),
  settingsRead('SETTINGS_READ'),
  settingsEdit('SETTINGS_EDIT'),
  auditRead('AUDIT_READ'),
  erasureManage('ERASURE_MANAGE');

  const AdminPermission(this.apiName);
  final String apiName;

  /// Droits connus de [names] ; un droit ajouté plus tard côté serveur est ignoré.
  static Set<AdminPermission> fromApi(Iterable<dynamic> names) => {
        for (final p in values)
          if (names.contains(p.apiName)) p,
      };

  /// Valeurs d'origine du serveur, pour une session qui ne précise pas ses droits (ouverte avant
  /// cette version) : le prochain renouvellement du jeton apporte les vrais.
  static Set<AdminPermission> defaultsOf(UserRole role) => switch (role) {
        UserRole.admin => values.toSet(),
        UserRole.secretary => const {studentRead, studentManage, packageRead, packageAdjust, staffRead, settingsRead},
        UserRole.instructor || UserRole.student => const {},
      };
}
