import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/contacts.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Contacts en attente de confirmation : recevoir un code, le saisir, ou renoncer au changement.
class PendingContactsCard extends StatefulWidget {
  const PendingContactsCard({
    super.key,
    required this.contacts,
    required this.verification,
    required this.onChanged,
    this.activated = true,
  });

  final PendingContacts contacts;

  /// Null : lecture seule.
  final ContactVerification? verification;
  final Future<void> Function() onChanged;

  /// Faux tant que le titulaire n'a pas activé son compte : il n'y a encore rien à confirmer.
  final bool activated;

  @override
  State<PendingContactsCard> createState() => _PendingContactsCardState();
}

class _PendingContactsCardState extends State<PendingContactsCard> {
  bool busy = false;

  Future<void> _run(Future<void> Function() action, String done, {bool reload = false}) async {
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars();
    setState(() => busy = true);
    try {
      await action();
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(context.t(done))));
      if (reload) await widget.onChanged();
    } catch (e) {
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(failureMessage(context, e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  Future<void> _enterCode(ContactKind kind, String value) async {
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars(), done = context.t('m1.contact.confirmed');
    final confirmed = await showDialog<bool>(
      context: context,
      builder: (_) => _CodeDialog(value: value, confirm: (code) => widget.verification!.confirm(kind, code)),
    );
    if (confirmed != true) return;
    messenger.showSnackBar(SnackBar(content: Text(done)));
    await widget.onChanged();
  }

  @override
  Widget build(BuildContext context) {
    final pending = widget.contacts.values, verification = widget.verification;
    if (pending.isEmpty) return const SizedBox.shrink();
    return Card(
      key: const Key('pending-contacts'),
      child: Padding(
        padding: const EdgeInsets.all(16),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            for (final MapEntry(key: kind, :value) in pending.entries) ...[
              Text(context.t('m1.contact.pending.${kind.name}'), style: Theme.of(context).textTheme.titleSmall),
              const SizedBox(height: 4),
              Text(value, textDirection: TextDirection.ltr),
              if (verification != null)
                Wrap(
                  spacing: 8,
                  children: [
                    if (widget.activated) ...[
                      TextButton(
                        key: Key('confirm-${kind.name}'),
                        onPressed: busy ? null : () => _enterCode(kind, value),
                        child: Text(context.t('m1.contact.enterCode')),
                      ),
                      TextButton(
                        key: Key('send-${kind.name}'),
                        onPressed: busy ? null : () => _run(() => verification.sendCode(kind), 'm1.contact.codeSent'),
                        child: Text(context.t('m1.contact.sendCode')),
                      ),
                    ],
                    TextButton(
                      key: Key('cancel-${kind.name}'),
                      onPressed: busy
                          ? null
                          : () => _run(() => verification.cancel(kind), 'm1.contact.cancelled', reload: true),
                      child: Text(context.t('m1.contact.cancel')),
                    ),
                  ],
                ),
              const SizedBox(height: 8),
            ],
            Text(
              context.t(widget.activated ? 'm1.contact.hint' : 'm1.contact.hintInvited'),
              style: Theme.of(context).textTheme.bodySmall,
            ),
          ],
        ),
      ),
    );
  }
}

class _CodeDialog extends StatefulWidget {
  const _CodeDialog({required this.value, required this.confirm});
  final String value;
  final Future<void> Function(String code) confirm;

  @override
  State<_CodeDialog> createState() => _CodeDialogState();
}

class _CodeDialogState extends State<_CodeDialog> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  final code = TextEditingController();

  @override
  void dispose() {
    controller.dispose();
    code.dispose();
    super.dispose();
  }

  Future<void> _submit() async {
    if (!form.currentState!.validate()) return;
    if (await controller.run(() => widget.confirm(code.text)) && mounted) Navigator.pop(context, true);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => AlertDialog(
          scrollable: true,
          title: Text(context.t('m1.contact.enterCode')),
          content: Form(
            key: form,
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(context.t('m1.contact.codeFor', {'value': widget.value})),
                const SizedBox(height: 12),
                OneTimeCodeField(controller: code, enabled: !controller.busy, onSubmitted: _submit),
                AuthSubmit(controller: controller, label: context.t('m1.contact.confirm'), onPressed: _submit),
                TextButton(onPressed: () => Navigator.pop(context), child: Text(context.t('m1.cancel'))),
              ],
            ),
          ),
        ),
      );
}
