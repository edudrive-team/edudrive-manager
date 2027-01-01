import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Administrateur : active ou désactive un compte après confirmation (§3.4.1). Le serveur ferme
/// les sessions d'un compte désactivé et trace l'action.
class AccountStatusButton extends StatefulWidget {
  const AccountStatusButton({
    super.key,
    required this.userId,
    required this.name,
    required this.status,
    required this.onChanged,
  });
  final String userId;
  final String name;
  final AccountStatus status;
  final Future<void> Function() onChanged;

  @override
  State<AccountStatusButton> createState() => _AccountStatusButtonState();
}

class _AccountStatusButtonState extends State<AccountStatusButton> {
  bool busy = false;

  Future<void> _change(bool disable) async {
    final staff = M1Scope.of(context).manageStaff;
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(context.t(disable ? 'm1.account.disable' : 'm1.account.enable')),
        content: Text(
          context.t(disable ? 'm1.account.disableConfirm' : 'm1.account.enableConfirm', {'name': widget.name}),
        ),
        actions: [
          TextButton(onPressed: () => Navigator.pop(context), child: Text(context.t('m1.cancel'))),
          FilledButton(
            key: const Key('confirm-status'),
            onPressed: () => Navigator.pop(context, true),
            child: Text(context.t(disable ? 'm1.account.disable' : 'm1.account.enable')),
          ),
        ],
      ),
    );
    if (confirmed != true || !mounted) return;
    setState(() => busy = true);
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars();
    try {
      await staff.setAccountStatus(widget.userId, disable ? AccountStatus.disabled : AccountStatus.active);
      if (!mounted) return;
      messenger.showSnackBar(
        SnackBar(content: Text(context.t(disable ? 'm1.account.disabled' : 'm1.account.enabled'))),
      );
      await widget.onChanged();
    } catch (e) {
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(failureMessage(context, e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    // Un compte en attente ne s'active pas à la main : c'est son titulaire qui le fait.
    final disable = widget.status == AccountStatus.active || widget.status == AccountStatus.pending;
    return OutlinedButton.icon(
      onPressed: busy ? null : () => _change(disable),
      icon: Icon(disable ? Icons.person_off_outlined : Icons.how_to_reg_outlined),
      label: Text(context.t(disable ? 'm1.account.disable' : 'm1.account.enable')),
    );
  }
}
