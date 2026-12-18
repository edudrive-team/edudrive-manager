import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import '../../domain/entities/planning_models.dart';
import '../../domain/entities/planning_drafts.dart';

class InstructorPeriodsPage extends StatefulWidget {
  const InstructorPeriodsPage({super.key});
  @override
  State<InstructorPeriodsPage> createState() => _InstructorPeriodsPageState();
}

class _InstructorPeriodsPageState extends State<InstructorPeriodsPage> {
  DateTime? date;
  String? instructorId;
  int revision = 0;
  Future<void> edit([InstructorPeriod? period]) async {
    final d = M2Scope.of(context);
    List<ResourceOption> instructors;
    if (d.session.instructorId != null) {
      instructors = [
        ResourceOption(d.session.instructorId!, d.session.displayName),
      ];
    } else {
      try {
        instructors = await d.instructors();
      } catch (error) {
        if (mounted) {
          ScaffoldMessenger.of(
            context,
          ).showSnackBar(SnackBar(content: Text(context.t(failureKey(error)))));
        }
        return;
      }
    }
    if (!mounted) return;
    String? selected =
        period?.instructorId ?? instructorId ?? d.session.instructorId;
    String kind =
        period?.kind ??
        (d.session.can('MANAGE_AVAILABILITY') ? 'AVAILABLE' : 'LEAVE');
    DateTime
    start =
        period?.start ?? date ?? d.time.dayStart(d.time.local(d.api.serverNow)),
    end =
        period?.end ?? (date ?? d.api.serverNow).add(const Duration(hours: 8));
    final reason = TextEditingController(text: period?.reason);
    try {
      await showCommand<InstructorPeriod>(
        context,
        canRetry: period != null,
        title: context.t(period == null ? 'createPeriod' : 'edit'),
        fields: (ctx, locked) => StatefulBuilder(
          builder: (ctx, update) => Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              ResourceField(
                label: ctx.t('instructor'),
                options: instructors,
                value: selected,
                enabled: !locked && period == null,
                changed: (v) => update(() => selected = v),
              ),
              DropdownButtonFormField<String>(
                initialValue: kind,
                isExpanded: true,
                decoration: InputDecoration(labelText: ctx.t('kind')),
                items:
                    [
                          if (d.session.can('MANAGE_AVAILABILITY'))
                            ...'AVAILABLE,UNAVAILABLE'.split(','),
                          if (d.session.can('REQUEST_LEAVE')) 'LEAVE',
                        ]
                        .map(
                          (k) =>
                              DropdownMenuItem(value: k, child: Text(ctx.t(k))),
                        )
                        .toList(),
                onChanged: locked || period != null
                    ? null
                    : (v) => update(() => kind = v!),
              ),
              SchoolDateField(
                value: start,
                withTime: true,
                enabled: !locked,
                labelKey: 'start',
                changed: (v) => update(() => start = v),
              ),
              SchoolDateField(
                value: end,
                withTime: true,
                enabled: !locked,
                labelKey: 'end',
                changed: (v) => update(() => end = v),
              ),
              TextFormField(
                controller: reason,
                readOnly: locked,
                maxLength: 500,
                decoration: InputDecoration(labelText: ctx.t('reason')),
                validator: kind == 'AVAILABLE'
                    ? null
                    : (v) => requiredText(ctx, v),
              ),
            ],
          ),
        ),
        prepare: () {
          final draft = PeriodDraft(
            instructorId: selected!,
            start: start,
            end: end,
            kind: kind,
            reason: reason.text.trim().isEmpty ? null : reason.text.trim(),
          );
          return () => d.planning.savePeriod(draft, id: period?.id);
        },
      );
    } finally {
      reason.dispose();
    }
    if (mounted) setState(() => revision++);
  }

  Future<void> decide(InstructorPeriod period, bool accepted) async {
    final d = M2Scope.of(context);
    await showCommand<InstructorPeriod>(
      context,
      title: context.t('confirmLeave'),
      fields: (ctx, locked) => Text(ctx.t(accepted ? 'approve' : 'reject')),
      prepare: () =>
          () => d.planning.decideLeave(period.id, accepted),
    );
    if (mounted) setState(() => revision++);
  }

  Future<void> cancel(InstructorPeriod period) async {
    final d = M2Scope.of(context);
    await showCommand<InstructorPeriod>(
      context,
      title: context.t('cancel'),
      fields: (ctx, locked) => Text(ctx.t('reviewChange')),
      prepare: () =>
          () => d.planning.cancelPeriod(period.id),
    );
    if (mounted) setState(() => revision++);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    date ??= d.time.dayStart(d.time.local(d.api.serverNow));
    instructorId ??= d.session.instructorId;
    final end = d.time.addDays(date!, 30);
    return ListenableBuilder(
      listenable: d.realtime,
      builder: (context, child) => ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text(
            context.t('availability'),
            style: Theme.of(context).textTheme.headlineSmall,
          ),
          SchoolDateField(
            value: date!,
            changed: (v) => setState(() => date = v),
          ),
          if (d.session.instructorId == null)
            AsyncPanel<List<ResourceOption>>(
              load: d.instructors,
              builder: (list) => ResourceField(
                label: context.t('instructor'),
                optional: d.session.can('VIEW_GLOBAL_CALENDAR'),
                options: list,
                value: instructorId,
                changed: (v) => setState(() => instructorId = v),
              ),
            ),
          if (d.session.can('MANAGE_AVAILABILITY') ||
              d.session.can('REQUEST_LEAVE'))
            FilledButton.icon(
              onPressed: edit,
              icon: const Icon(Icons.add),
              label: Text(context.t('createPeriod')),
            ),
          AsyncPanel<List<InstructorPeriod>>(
            identity: '$date:$instructorId',
            revision: revision + d.realtime.revision,
            load: () => d.planning.periods(
              CalendarQuery(start: date!, end: end, instructorId: instructorId),
            ),
            builder: (periods) => Column(
              children: [
                if (periods.isEmpty)
                  Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(context.t('empty')),
                  ),
                for (final period in periods)
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Text(
                            context.t(period.kind),
                            style: Theme.of(context).textTheme.titleMedium,
                          ),
                          Text(
                            '${d.time.date(period.start, language)} · ${d.time.clock(period.start, language)} – ${d.time.date(period.end, language)} ${d.time.clock(period.end, language)}',
                          ),
                          if (period.reason != null) Text(period.reason!),
                          Align(
                            alignment: AlignmentDirectional.centerStart,
                            child: StatusChip(period.status),
                          ),
                          Wrap(
                            spacing: 8,
                            children: [
                              if (period.kind != 'LEAVE' &&
                                  period.status == 'APPROVED' &&
                                  d.session.can('MANAGE_AVAILABILITY'))
                                TextButton(
                                  onPressed: () => edit(period),
                                  child: Text(context.t('edit')),
                                ),
                              if (period.status != 'CANCELLED' &&
                                  (period.kind == 'LEAVE'
                                      ? d.session.can('APPROVE_LEAVE')
                                      : d.session.can('MANAGE_AVAILABILITY')))
                                TextButton(
                                  onPressed: () => cancel(period),
                                  child: Text(context.t('cancel')),
                                ),
                              if (period.kind == 'LEAVE' &&
                                  period.status == 'PENDING' &&
                                  d.session.can('APPROVE_LEAVE')) ...[
                                TextButton(
                                  onPressed: () => decide(period, true),
                                  child: Text(context.t('approve')),
                                ),
                                TextButton(
                                  onPressed: () => decide(period, false),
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
            ),
          ),
        ],
      ),
    );
  }
}
