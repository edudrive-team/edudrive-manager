import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/privacy.dart';
import '../state/paged_controller.dart';
import '../widgets/paged_list.dart';

/// Administrateur : demandes d'effacement en attente (§3.5.9), à approuver ou refuser.
class ErasureRequestsPage extends StatefulWidget {
  const ErasureRequestsPage({super.key});

  @override
  State<ErasureRequestsPage> createState() => _ErasureRequestsPageState();
}

class _ErasureRequestsPageState extends State<ErasureRequestsPage> {
  PagedController<ErasureRequestItem>? controller;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final requests = M1Scope.of(context).erasureRequests;
    controller ??= PagedController((page) => requests.pending(page: page))..reload();
  }

  @override
  void dispose() {
    controller?.dispose();
    super.dispose();
  }

  Future<void> _decide(ErasureRequestItem item) async {
    final approved = await showDialog<bool>(
      context: context,
      builder: (_) => _DecisionDialog(requestId: item.request.id),
    );
    if (!mounted) return;
    if (approved != null) {
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(content: Text(context.t(approved ? 'm1.erasure.approved' : 'm1.erasure.rejected'))),
      );
    }
    // Même après un simple retour : la demande a pu être annulée ou traitée ailleurs.
    await controller!.reload();
  }

  @override
  Widget build(BuildContext context) => PagedList<ErasureRequestItem>(
        controller: controller!,
        empty: context.t('m1.erasure.empty'),
        itemBuilder: (context, item) => ListTile(
          key: ValueKey('erasure-${item.request.id}'),
          title: Text('${item.firstName} ${item.lastName}'),
          subtitle: Text([
            context.t('m1.erasure.requestedOn', {'date': formatDate(item.request.requestedAt.toLocal())}),
            ?item.contact,
          ].join(' · ')),
          trailing: const Icon(Icons.chevron_right),
          onTap: () => _decide(item),
        ),
      );
}

/// Relit la demande et ses empêchements, puis décide. Renvoie vrai si effacée, faux si refusée.
class _DecisionDialog extends StatefulWidget {
  const _DecisionDialog({required this.requestId});
  final String requestId;

  @override
  State<_DecisionDialog> createState() => _DecisionDialogState();
}

class _DecisionDialogState extends State<_DecisionDialog> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  final reason = TextEditingController();
  bool confirmed = false;

  @override
  void dispose() {
    controller.dispose();
    reason.dispose();
    super.dispose();
  }

  Future<void> _run(bool approve, Future<void> Function() action) async {
    if (await controller.run(action) && mounted) Navigator.pop(context, approve);
  }

  @override
  Widget build(BuildContext context) {
    final requests = M1Scope.of(context).erasureRequests;
    return Dialog(
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 520),
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(24),
          child: M1AsyncView<ErasureReview>(
            load: () => requests.review(widget.requestId),
            builder: (context, review, _) => ListenableBuilder(
              listenable: controller,
              builder: (context, _) => _content(context, review),
            ),
          ),
        ),
      ),
    );
  }

  Widget _content(BuildContext context, ErasureReview review) {
    final requests = M1Scope.of(context).erasureRequests;
    final item = review.item, request = item.request, theme = Theme.of(context), idle = !controller.busy;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      mainAxisSize: MainAxisSize.min,
      children: [
        Text('${item.firstName} ${item.lastName}', style: theme.textTheme.titleLarge),
        if (item.contact != null) Text(item.contact!),
        Text(context.t('m1.erasure.requestedOn', {'date': formatDateTime(request.requestedAt)})),
        if (request.reason != null) Text(context.t('m1.erasure.reason', {'value': request.reason!})),
        const SizedBox(height: 12),
        if (review.blockers.isEmpty)
          Text(context.t('m1.erasure.noBlocker'))
        else ...[
          Text(context.t('m1.erasure.blockers'), style: TextStyle(color: theme.colorScheme.error)),
          for (final blocker in review.blockers.values.expand((b) => b)) Text('• $blocker'),
        ],
        if (review.canApprove) ...[
          CheckboxListTile(
            contentPadding: EdgeInsets.zero,
            controlAffinity: ListTileControlAffinity.leading,
            title: Text(context.t('m1.erasure.irreversible')),
            value: confirmed,
            onChanged: idle ? (v) => setState(() => confirmed = v!) : null,
          ),
          FilledButton(
            key: const Key('erasure-approve'),
            style: FilledButton.styleFrom(
              backgroundColor: theme.colorScheme.error,
              foregroundColor: theme.colorScheme.onError,
            ),
            onPressed: idle && confirmed ? () => _run(true, () => requests.approve(review)) : null,
            child: Text(context.t('m1.erasure.approve')),
          ),
        ],
        const Divider(height: 32),
        Form(
          key: form,
          child: TextFormField(
            controller: reason,
            readOnly: !idle,
            maxLength: 500,
            maxLines: 3,
            minLines: 1,
            decoration: InputDecoration(label: FittedLabel(context.t('m1.erasure.rejectReason'))),
            validator: (v) => (v ?? '').trim().isEmpty ? context.t('m1.error.reasonRequired') : null,
          ),
        ),
        if (controller.failure != null)
          Padding(
            padding: const EdgeInsets.symmetric(vertical: 8),
            child: Text(
              authFailureMessage(context, controller.failure!),
              style: TextStyle(color: theme.colorScheme.error),
            ),
          ),
        OverflowBar(
          alignment: MainAxisAlignment.end,
          spacing: 8,
          children: [
            TextButton(onPressed: idle ? () => Navigator.pop(context) : null, child: Text(context.t('m1.cancel'))),
            OutlinedButton(
              key: const Key('erasure-reject'),
              onPressed: idle
                  ? () {
                      if (form.currentState!.validate()) {
                        _run(false, () => requests.reject(request, reason: reason.text));
                      }
                    }
                  : null,
              child: Text(context.t('m1.erasure.reject')),
            ),
          ],
        ),
      ],
    );
  }
}
