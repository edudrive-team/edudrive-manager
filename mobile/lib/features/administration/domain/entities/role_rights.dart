import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/user_role.dart';

/// Une colonne de la matrice rôle × droit.
class RoleRights {
  const RoleRights({required this.role, required this.granted, required this.locked});

  final UserRole role;
  final Set<AdminPermission> granted;

  /// Droits que ce rôle garde toujours.
  final Set<AdminPermission> locked;
}
