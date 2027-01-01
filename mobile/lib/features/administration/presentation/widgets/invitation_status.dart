import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import 'student_labels.dart';

/// « Invitation envoyée » ou « Activé », et le renvoi de l'invitation tant que le compte attend son
/// titulaire.
class InvitationStatus extends StatefulWidget {
  const InvitationStatus({
    super.key,
    required this.status,
    required this.invitedAt,
    required this.resend,
    required this.onChanged,
  });

  final AccountStatus status;
  final DateTime? invitedAt;

  /// Null : l'utilisateur ne peut pas renvoyer l'invitation.
  final Future<void> Function()? resend;
  final Future<void> Function() onChanged;

  @override
  State<InvitationStatus> createState() => _InvitationStatusState();
}

class _InvitationStatusState extends State<InvitationStatus> {
  bool busy = false;

  Future<void> _resend() async {
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars();
    setState(() => busy = true);
    try {
      await widget.resend!();
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(context.t('m1.invitation.resent'))));
      await widget.onChanged();
    } catch (e) {
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(failureMessage(context, e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final pending = widget.status == AccountStatus.pending, sent = widget.invitedAt;
    final label = switch (widget.status) {
      AccountStatus.active => context.t('m1.invitation.activated'),
      AccountStatus.pending when sent != null => context.t('m1.invitation.sent', {'date': formatDateTime(sent)}),
      _ => accountStatusLabel(context, widget.status),
    };
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Row(
          key: const Key('invitation-status'),
          children: [
            Icon(
              switch (widget.status) {
                AccountStatus.active => Icons.verified_user_outlined,
                AccountStatus.pending => Icons.mark_email_unread_outlined,
                _ => Icons.person_off_outlined,
              },
              size: 18,
            ),
            const SizedBox(width: 8),
            Expanded(child: Text(label)),
          ],
        ),
        if (pending && widget.resend != null)
          TextButton.icon(
            key: const Key('resend-invitation'),
            onPressed: busy ? null : _resend,
            icon: const Icon(Icons.send_outlined),
            label: Text(context.t(sent == null ? 'm1.invitation.send' : 'm1.invitation.resend')),
          ),
      ],
    );
  }
}
