import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../domain/entities/booking_models.dart';
import '../widgets/lesson_card.dart';
import 'lesson_detail_page.dart';

class ChangeRequestsPage extends StatefulWidget {
  const ChangeRequestsPage({super.key});
  @override
  State<ChangeRequestsPage> createState() => _ChangeRequestsPageState();
}

class _ChangeRequestsPageState extends State<ChangeRequestsPage> {
  int revision = 0;
  Future<void> decide(ChangeRequest request, bool accepted) async {
    final d = M2Scope.of(context), reason = TextEditingController();
    try {
      await showCommand<ChangeRequest>(
        context,
        title: context.t(accepted ? 'approve' : 'reject'),
        fields: (ctx, locked) => Column(
          children: [
            Text(ctx.t(request.action)),
            Text(request.explanation),
            TextFormField(
              controller: reason,
              readOnly: locked,
              maxLength: 500,
              decoration: InputDecoration(labelText: ctx.t('decisionReason')),
              validator: (v) => requiredText(ctx, v),
            ),
          ],
        ),
        prepare: () {
          final key = newCommandId(), text = reason.text.trim();
          return () => d.booking.decide(request.id, accepted, text, key);
        },
      );
    } finally {
      reason.dispose();
    }
    if (mounted) setState(() => revision++);
  }

  Widget cards(List<ChangeRequest> requests) => Column(
    children: [
      if (requests.isEmpty)
        Padding(
          padding: const EdgeInsets.all(24),
          child: Text(context.t('empty')),
        ),
      for (final request in requests)
        Card(
          child: Padding(
            padding: const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(
                  context.t(request.action),
                  style: Theme.of(context).textTheme.titleMedium,
                ),
                Text(context.t(request.reason)),
                Text(request.explanation),
                Align(
                  alignment: AlignmentDirectional.centerStart,
                  child: StatusChip(request.status),
                ),
                if (request.decisionReason != null)
                  Text(request.decisionReason!),
                Wrap(
                  spacing: 8,
                  children: [
                    TextButton(
                      onPressed: () => Navigator.push(
                        context,
                        MaterialPageRoute<void>(
                          builder: (_) =>
                              LessonDetailPage(id: request.lessonId),
                        ),
                      ),
                      child: Text(context.t('view')),
                    ),
                    if (M2Scope.of(context).session.can('ARBITRATE') &&
                        request.status == 'PENDING') ...[
                      TextButton(
                        onPressed: () => decide(request, true),
                        child: Text(context.t('approve')),
                      ),
                      TextButton(
                        onPressed: () => decide(request, false),
                        child: Text(context.t('reject')),
                      ),
                    ],
                  ],
                ),
              ],
            ),
          ),
        ),
    ],
  );
  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    return ListView(
      padding: const EdgeInsets.all(20),
      children: [
        Row(
          children: [
            Expanded(
              child: Text(
                context.t('arbitration'),
                style: Theme.of(context).textTheme.headlineSmall,
              ),
            ),
            IconButton(
              tooltip: context.t('refresh'),
              onPressed: () => setState(() => revision++),
              icon: const Icon(Icons.refresh),
            ),
          ],
        ),
        if (d.session.can('ARBITRATE'))
          ListenableBuilder(
            listenable: d.realtime,
            builder: (context, child) => AsyncPanel<List<ChangeRequest>>(
              revision: revision + d.realtime.revision,
              load: d.booking.pendingChanges,
              builder: cards,
            ),
          )
        else ...[
          Text(context.t('localRequests')),
          Text(context.t('requestTrackingNote')),
          ListenableBuilder(
            listenable: d.state,
            builder: (context, child) => cards(d.state.submitted),
          ),
        ],
      ],
    );
  }
}
