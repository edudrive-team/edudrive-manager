import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/role_rights.dart';
import '../widgets/account_fields.dart';

/// Administrateur : matrice rôle × droit (cahier §3.4.1). Une ligne par droit, une case par rôle ;
/// chaque changement est enregistré aussitôt et s'applique à la requête suivante.
///
/// Les cases passent à la ligne : la matrice reste lisible sur un téléphone et en grands caractères.
class RolePermissionsPage extends StatelessWidget {
  const RolePermissionsPage({super.key});

  @override
  Widget build(BuildContext context) => M1AsyncView<List<RoleRights>>(
        load: M1Scope.of(context).manageRoles.matrix,
        builder: (context, roles, _) => _Matrix(initial: roles),
      );
}

class _Matrix extends StatefulWidget {
  const _Matrix({required this.initial});
  final List<RoleRights> initial;

  @override
  State<_Matrix> createState() => _MatrixState();
}

class _MatrixState extends State<_Matrix> {
  late List<RoleRights> roles = widget.initial;
  bool busy = false;

  Future<void> _set(RoleRights role, AdminPermission permission, bool granted) async {
    final manage = M1Scope.of(context).manageRoles;
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars();
    setState(() => busy = true);
    try {
      final updated = await manage.set(role, permission, granted);
      if (!mounted) return;
      setState(() => roles = updated);
      messenger.showSnackBar(SnackBar(
        content: Text(context.t(granted ? 'm1.roles.granted' : 'm1.roles.revoked', {
          'permission': permissionLabel(context, permission),
          'role': roleLabel(context, role.role),
        })),
      ));
    } catch (e) {
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(failureMessage(context, e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => ListView(
        padding: const EdgeInsets.all(16),
        children: [
          Text(context.t('m1.roles.hint')),
          const SizedBox(height: 8),
          for (final permission in AdminPermission.values)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(permissionLabel(context, permission), style: Theme.of(context).textTheme.titleSmall),
                    const SizedBox(height: 4),
                    Wrap(spacing: 8, children: [for (final role in roles) _cell(context, role, permission)]),
                  ],
                ),
              ),
            ),
        ],
      );

  Widget _cell(BuildContext context, RoleRights role, AdminPermission permission) {
    final granted = role.granted.contains(permission), locked = role.locked.contains(permission);
    return FilterChip(
      key: Key('${role.role.name}-${permission.name}'),
      label: Text(roleLabel(context, role.role)),
      avatar: locked ? const Icon(Icons.lock_outline) : null,
      showCheckmark: !locked,
      tooltip: locked ? context.t('m1.roles.locked') : null,
      selected: granted,
      onSelected: busy || locked ? null : (on) => _set(role, permission, on),
    );
  }
}

String permissionLabel(BuildContext context, AdminPermission permission) =>
    context.t('m1.permission.${permission.name}');
