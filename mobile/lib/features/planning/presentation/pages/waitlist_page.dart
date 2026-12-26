import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import '../../domain/entities/planning_models.dart';
import '../../domain/entities/planning_drafts.dart';
import '../../domain/usecases/replace_wait_entry.dart';

class WaitlistPage extends StatefulWidget {
  const WaitlistPage({super.key});
  @override
  State<WaitlistPage> createState() => _WaitlistPageState();
}

class _WaitData {
  const _WaitData(this.entries, this.types);
  final List<WaitEntry> entries;
  final List<LessonType> types;
}

class _WaitlistPageState extends State<WaitlistPage> {
  int revision = 0;
  String? studentId;
  Future<void> edit([WaitEntry? old]) async {
    final d = M2Scope.of(context);
    BookingCatalog catalog;
    try {
      catalog = await loadBookingCatalog(d);
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(SnackBar(content: Text(context.t(failureKey(error)))));
      }
      return;
    }
    if (!mounted) return;
    String? student = old?.studentId ?? studentId ?? d.session.studentId,
        type = old?.typeId,
        instructor = old?.instructorId,
        vehicle = old?.vehicleId;
    DateTime from = old?.from ?? d.api.serverNow.add(const Duration(days: 1)),
        to = old?.to ?? d.api.serverNow.add(const Duration(days: 3));
    await showCommand<WaitEntry>(
      context,
      title: context.t(old == null ? 'joinWaitlist' : 'preferences'),
      fields: (ctx, locked) => StatefulBuilder(
        builder: (ctx, update) => Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            if (old != null)
              Padding(
                padding: const EdgeInsets.only(bottom: 16),
                child: Text(ctx.t('replaceWaitWarning')),
              ),
            ResourceField(
              label: ctx.t('student'),
              options: catalog.students,
              value: student,
              enabled: !locked && old == null && d.session.studentId == null,
              changed: (v) => update(() => student = v),
            ),
            ResourceField(
              label: ctx.t('type'),
              options: catalog.types
                  .map((t) => ResourceOption(t.id, t.name))
                  .toList(),
              value: type,
              enabled: !locked,
              changed: (v) => update(() => type = v),
            ),
            ResourceField(
              label: ctx.t('instructor'),
              optional: true,
              options: catalog.instructors,
              value: instructor,
              enabled: !locked,
              changed: (v) => update(() => instructor = v),
            ),
            ResourceField(
              label: ctx.t('vehicle'),
              optional: true,
              options: catalog.vehicles,
              value: vehicle,
              enabled: !locked,
              changed: (v) => update(() => vehicle = v),
            ),
            SchoolDateField(
              value: from,
              withTime: true,
              labelKey: 'start',
              enabled: !locked,
              changed: (v) => update(() => from = v),
            ),
            SchoolDateField(
              value: to,
              withTime: true,
              labelKey: 'end',
              enabled: !locked,
              changed: (v) => update(() => to = v),
            ),
          ],
        ),
      ),
      prepare: () {
        final draft = WaitDraft(
          studentId: student!,
          typeId: type!,
          from: from,
          to: to,
          instructorId: instructor,
          vehicleId: vehicle,
        );
        if (old != null) {
          final useCase = ReplaceWaitEntry(
            d.planning,
            old.id,
            draft,
            newCommandId(),
            newCommandId(),
          );
          return useCase.call;
        }
        final key = newCommandId();
        return () => d.planning.join(draft, key);
      },
    );
    if (mounted) setState(() => revision++);
  }

  Future<void> cancel(WaitEntry entry) async {
    final d = M2Scope.of(context);
    await showCommand<WaitEntry>(
      context,
      title: context.t('remove'),
      fields: (ctx, locked) => Text(ctx.t('confirmLeave')),
      prepare: () {
        final key = newCommandId();
        return () => d.planning.cancelWait(entry.id, key);
      },
    );
    if (mounted) setState(() => revision++);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    studentId ??= d.session.studentId;
    return ListenableBuilder(
      listenable: d.realtime,
      builder: (context, child) => ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  context.t('waitlist'),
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
          if (d.session.studentId == null)
            AsyncPanel<List<ResourceOption>>(
              load: d.students,
              builder: (list) => ResourceField(
                label: context.t('student'),
                options: list,
                optional: true,
                value: studentId,
                changed: (v) => setState(() => studentId = v),
              ),
            ),
          if (d.session.can('REQUEST_LESSON'))
            FilledButton.icon(
              onPressed: edit,
              icon: const Icon(Icons.playlist_add),
              label: Text(context.t('joinWaitlist')),
            ),
          AsyncPanel<_WaitData>(
            identity: studentId ?? 'global',
            revision: revision + d.realtime.revision,
            load: () async {
              final result = await Future.wait<dynamic>([
                d.planning.waitlist(studentId),
                d.booking.types(),
              ]);
              return _WaitData(
                result[0] as List<WaitEntry>,
                result[1] as List<LessonType>,
              );
            },
            builder: (data) => Column(
              children: [
                if (data.entries.isEmpty)
                  Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(context.t('empty')),
                  ),
                for (final entry in data.entries)
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Text(
                            data.types
                                    .where((t) => t.id == entry.typeId)
                                    .firstOrNull
                                    ?.name ??
                                context.t('type'),
                            style: Theme.of(context).textTheme.titleMedium,
                          ),
                          Text(
                            '${d.time.date(entry.from, language)} · ${d.time.clock(entry.from, language)} — ${d.time.date(entry.to, language)} · ${d.time.clock(entry.to, language)}',
                          ),
                          Align(
                            alignment: AlignmentDirectional.centerStart,
                            child: StatusChip(entry.status),
                          ),
                          if (entry.status == 'ACTIVE')
                            Wrap(
                              spacing: 8,
                              children: [
                                if (d.session.can('REQUEST_LESSON'))
                                  TextButton(
                                    onPressed: () => edit(entry),
                                    child: Text(context.t('preferences')),
                                  ),
                                if (d.session.can('CANCEL_LESSON'))
                                  TextButton(
                                    onPressed: () => cancel(entry),
                                    child: Text(context.t('remove')),
                                  ),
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
