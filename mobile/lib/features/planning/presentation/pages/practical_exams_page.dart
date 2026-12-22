import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import '../../domain/entities/planning_models.dart';
import '../../domain/entities/planning_drafts.dart';

class PracticalExamsPage extends StatefulWidget {
  const PracticalExamsPage({super.key});
  @override
  State<PracticalExamsPage> createState() => _PracticalExamsPageState();
}

class _PracticalExamsPageState extends State<PracticalExamsPage> {
  DateTime? date;
  int revision = 0;
  Future<void> edit([PracticalSession? old]) async {
    final d = M2Scope.of(context);
    List<List<ResourceOption>> resources;
    try {
      resources = await Future.wait([d.instructors(), d.vehicles()]);
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(SnackBar(content: Text(context.t(failureKey(error)))));
      }
      return;
    }
    if (!mounted) return;
    String? instructor = old?.instructorId, vehicle = old?.vehicleId;
    DateTime start = old?.start ?? date ?? d.api.serverNow,
        end =
            old?.end ?? (date ?? d.api.serverNow).add(const Duration(hours: 2));
    final capacity = TextEditingController(text: '${old?.capacity ?? 5}'),
        category = TextEditingController(text: old?.category ?? ''),
        location = TextEditingController(text: old?.location ?? '');
    try {
      await showCommand<PracticalSession>(
        context,
        title: context.t(old == null ? 'createExam' : 'edit'),
        fields: (ctx, locked) => StatefulBuilder(
          builder: (ctx, update) => Column(
            children: [
              TextFormField(
                controller: category,
                readOnly: locked,
                decoration: InputDecoration(labelText: ctx.t('category')),
                validator: (v) => requiredText(ctx, v),
                maxLength: 30,
              ),
              ResourceField(
                label: ctx.t('instructor'),
                options: resources[0],
                value: instructor,
                enabled: !locked,
                changed: (v) => update(() => instructor = v),
              ),
              ResourceField(
                label: ctx.t('vehicle'),
                options: resources[1],
                value: vehicle,
                enabled: !locked,
                changed: (v) => update(() => vehicle = v),
              ),
              SchoolDateField(
                value: start,
                withTime: true,
                labelKey: 'start',
                enabled: !locked,
                changed: (v) => update(() => start = v),
              ),
              SchoolDateField(
                value: end,
                withTime: true,
                labelKey: 'end',
                enabled: !locked,
                changed: (v) => update(() => end = v),
              ),
              TextFormField(
                controller: capacity,
                readOnly: locked,
                keyboardType: TextInputType.number,
                decoration: InputDecoration(labelText: ctx.t('capacity')),
                validator: (v) => int.tryParse(v ?? '') == null
                    ? ctx.t('invalidNumber')
                    : null,
              ),
              TextFormField(
                controller: location,
                readOnly: locked,
                decoration: InputDecoration(labelText: ctx.t('location')),
                validator: (v) => requiredText(ctx, v),
                maxLength: 200,
              ),
            ],
          ),
        ),
        prepare: () {
          final key = newCommandId(),
              draft = ExamDraft(
                category: category.text.trim(),
                instructorId: instructor!,
                vehicleId: vehicle!,
                start: start,
                end: end,
                capacity: int.parse(capacity.text),
                location: location.text.trim(),
              );
          return () => d.planning.saveExam(
            draft,
            key,
            id: old?.id,
            version: old?.version,
          );
        },
      );
    } finally {
      capacity.dispose();
      category.dispose();
      location.dispose();
    }
    if (mounted) setState(() => revision++);
  }

  Future<void> cancel(PracticalSession session) async {
    final d = M2Scope.of(context);
    await showCommand<PracticalSession>(
      context,
      title: context.t('cancel'),
      fields: (ctx, locked) => Text(ctx.t('reviewChange')),
      prepare: () {
        final key = newCommandId();
        return () => d.planning.cancelExam(session.id, session.version, key);
      },
    );
    if (mounted) setState(() => revision++);
  }

  Future<void> register(PracticalSession session) async {
    final d = M2Scope.of(context);
    List<ResourceOption> students;
    try {
      students = await d.students();
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(SnackBar(content: Text(context.t(failureKey(error)))));
      }
      return;
    }
    if (!mounted) return;
    String? student = d.session.studentId;
    await showCommand<ExamRegistration>(
      context,
      title: context.t('register'),
      fields: (ctx, locked) => StatefulBuilder(
        builder: (ctx, update) => ResourceField(
          label: ctx.t('student'),
          options: students,
          value: student,
          enabled: !locked && d.session.studentId == null,
          changed: (v) => update(() => student = v),
        ),
      ),
      prepare: () {
        final key = newCommandId(), selected = student!;
        return () => d.planning.register(session.id, selected, key);
      },
    );
    if (mounted) setState(() => revision++);
  }

  Future<void> withdraw(ExamRegistration registration) async {
    final d = M2Scope.of(context);
    await showCommand<ExamRegistration>(
      context,
      title: context.t('remove'),
      fields: (ctx, locked) => Text(ctx.t('confirmLeave')),
      prepare: () {
        final key = newCommandId();
        return () => d.planning.cancelRegistration(registration.id, key);
      },
    );
    if (mounted) setState(() => revision++);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    date ??= d.time.dayStart(d.time.local(d.api.serverNow));
    final scope = d.scope,
        query = CalendarQuery(
          start: date!,
          end: d.time.addDays(date!, 30),
          studentId: d.scope.studentId,
          instructorId: d.scope.instructorId,
        );
    return ListenableBuilder(
      listenable: d.realtime,
      builder: (context, child) => ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  context.t('exams'),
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
          SchoolDateField(
            value: date!,
            changed: (v) => setState(() => date = v),
          ),
          if (d.session.can('SCHEDULE_LESSON'))
            FilledButton.icon(
              onPressed: edit,
              icon: const Icon(Icons.add),
              label: Text(context.t('createExam')),
            ),
          AsyncPanel<List<PracticalSession>>(
            identity: '$date',
            revision: revision + d.realtime.revision,
            load: () => d.planning.exams(query),
            builder: (sessions) => Column(
              children: [
                if (sessions.isEmpty)
                  Padding(
                    padding: const EdgeInsets.all(24),
                    child: Text(context.t('empty')),
                  ),
                for (final session in sessions)
                  Card(
                    child: Padding(
                      padding: const EdgeInsets.all(16),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Text(
                            '${context.t('exams')} · ${session.category}',
                            style: Theme.of(context).textTheme.titleMedium,
                          ),
                          Text(
                            '${d.time.date(session.start, language)} · ${d.time.clock(session.start, language)} – ${d.time.clock(session.end, language)}',
                          ),
                          Text(session.location),
                          Align(
                            alignment: AlignmentDirectional.centerStart,
                            child: StatusChip(session.status),
                          ),
                          ExpansionTile(
                            tilePadding: EdgeInsets.zero,
                            title: Text(context.t('registrations')),
                            children: [
                              AsyncPanel<List<ExamRegistration>>(
                                identity: session.id,
                                revision: revision + d.realtime.revision,
                                load: () => d.planning.registrations(
                                  session.id,
                                  studentId: scope.studentId,
                                ),
                                builder: (registrations) => Column(
                                  children: [
                                    Text(
                                      context.t(
                                        scope.studentId == null
                                            ? 'availablePlaces'
                                            : 'capacityOnly',
                                        {
                                          'value': scope.studentId == null
                                              ? '${(session.capacity - registrations.where((r) => r.status == 'ACTIVE').length).clamp(0, session.capacity)}'
                                              : '${session.capacity}',
                                        },
                                      ),
                                    ),
                                    for (final registration in registrations)
                                      ListTile(
                                        title: Text(
                                          d
                                                  .names[registration.studentId]
                                                  ?.label ??
                                              (registration.studentId ==
                                                      d.session.studentId
                                                  ? d.session.displayName
                                                  : context.t('student')),
                                        ),
                                        subtitle: Text(
                                          context.t(registration.status),
                                        ),
                                        trailing:
                                            registration.status == 'ACTIVE' &&
                                                session.status == 'SCHEDULED' &&
                                                d.session.can('CANCEL_LESSON')
                                            ? TextButton(
                                                onPressed: () =>
                                                    withdraw(registration),
                                                child: Text(
                                                  context.t('remove'),
                                                ),
                                              )
                                            : null,
                                      ),
                                  ],
                                ),
                              ),
                            ],
                          ),
                          Wrap(
                            spacing: 8,
                            children: [
                              if (session.status == 'SCHEDULED' &&
                                  d.session.can('REQUEST_LESSON'))
                                TextButton(
                                  onPressed: () => register(session),
                                  child: Text(context.t('register')),
                                ),
                              if (session.status == 'SCHEDULED' &&
                                  d.session.can('SCHEDULE_LESSON')) ...[
                                TextButton(
                                  onPressed: () => edit(session),
                                  child: Text(context.t('edit')),
                                ),
                                TextButton(
                                  onPressed: () => cancel(session),
                                  child: Text(context.t('cancel')),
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
