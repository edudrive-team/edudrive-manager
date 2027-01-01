import 'package:material_ui/material_ui.dart';

import '../../../pedagogy/presentation/pages/session_page.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../domain/entities/booking_models.dart';
import '../../domain/entities/booking_drafts.dart';
import '../widgets/lesson_card.dart';
import 'booking_search_page.dart';

class LessonDetailPage extends StatefulWidget {
  const LessonDetailPage({super.key, required this.id});
  final String id;
  @override
  State<LessonDetailPage> createState() => _LessonDetailPageState();
}

class _LessonDetailPageState extends State<LessonDetailPage> {
  int revision = 0;
  Future<void> edit(Lesson lesson, String action) async {
    final d = M2Scope.of(context);
    List<ResourceOption> instructors = [], vehicles = [];
    if (['reschedules', 'assignments', 'schedule', 'change'].contains(action)) {
      try {
        final resources = await Future.wait([d.instructors(), d.vehicles()]);
        instructors = resources[0];
        vehicles = resources[1];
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
    var start = lesson.start,
        instructor = lesson.instructorId,
        vehicle = lesson.vehicleId;
    String reason = 'PERSONAL', requestedAction = 'CANCEL';
    bool justified = false, overdraft = false;
    final explanation = TextEditingController();
    try {
      final result = await showCommand<Object>(
        context,
        title: context.t(switch (action) {
          'cancellations' => 'cancel',
          'reschedules' => 'reschedule',
          'assignments' || 'schedule' => 'assignment',
          'absences' => 'absence',
          'confirmations' => 'confirmBooking',
          _ => 'requestChange',
        }),
        fields: (dialogContext, locked) => StatefulBuilder(
          builder: (ctx, update) => Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(ctx.t('reviewChange')),
              const SizedBox(height: 12),
              if (action == 'change')
                DropdownButtonFormField<String>(
                  initialValue: requestedAction,
                  isExpanded: true,
                  decoration: InputDecoration(labelText: ctx.t('kind')),
                  items: ['CANCEL', 'RESCHEDULE', 'REASSIGN']
                      .map(
                        (a) =>
                            DropdownMenuItem(value: a, child: Text(ctx.t(a))),
                      )
                      .toList(),
                  onChanged: locked
                      ? null
                      : (v) => update(() => requestedAction = v!),
                ),
              if (['reschedules', 'assignments', 'schedule'].contains(action) ||
                  (action == 'change' && requestedAction != 'CANCEL')) ...[
                SchoolDateField(
                  value: start,
                  withTime: true,
                  enabled: !locked,
                  labelKey: 'start',
                  changed: (v) => update(() => start = v),
                ),
                ResourceField(
                  label: ctx.t('instructor'),
                  options: instructors,
                  value: instructor,
                  enabled: !locked,
                  changed: (v) => update(() => instructor = v),
                ),
                ResourceField(
                  label: ctx.t('vehicle'),
                  options: vehicles,
                  value: vehicle,
                  enabled: !locked,
                  changed: (v) => update(() => vehicle = v),
                ),
              ],
              if (action == 'cancellations' || action == 'change')
                DropdownButtonFormField<String>(
                  initialValue: reason,
                  decoration: InputDecoration(labelText: ctx.t('reason')),
                  isExpanded: true,
                  items:
                      [
                            'PERSONAL',
                            'WEATHER',
                            'SCHOOL_BREAKDOWN',
                            'JUSTIFIED_ABSENCE',
                          ]
                          .map(
                            (r) => DropdownMenuItem(
                              value: r,
                              child: Text(ctx.t(r)),
                            ),
                          )
                          .toList(),
                  onChanged: locked ? null : (v) => update(() => reason = v!),
                ),
              if (action == 'change')
                TextFormField(
                  controller: explanation,
                  readOnly: locked,
                  maxLength: 500,
                  decoration: InputDecoration(labelText: ctx.t('explanation')),
                  validator: (v) => requiredText(ctx, v),
                ),
              if (action == 'absences' && d.session.can('ARBITRATE'))
                CheckboxListTile(
                  title: Text(ctx.t('justified')),
                  value: justified,
                  onChanged: locked
                      ? null
                      : (v) => update(() => justified = v ?? false),
                ),
              if (action == 'confirmations' &&
                  d.session.can('OVERRIDE_BALANCE'))
                CheckboxListTile(
                  title: Text(ctx.t('overdraft')),
                  value: overdraft,
                  onChanged: locked
                      ? null
                      : (v) => update(() => overdraft = v ?? false),
                ),
            ],
          ),
        ),
        prepare: () {
          final key = newCommandId(),
              draft = LessonEdit(
                lessonId: lesson.id,
                version: lesson.version,
                action: action == 'change' ? requestedAction : action,
                start: start,
                instructorId: instructor,
                vehicleId: vehicle,
                reason: reason,
                explanation: explanation.text.trim(),
                justified: justified,
                allowOverdraft: overdraft,
              );
          return action == 'change'
              ? () => d.booking.requestChange(draft, key)
              : () => d.booking.edit(draft, key);
        },
      );
      if (result is ChangeRequest) d.state.record(result);
    } finally {
      explanation.dispose();
    }
    if (mounted) setState(() => revision++);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    return Scaffold(
      appBar: AppBar(
        title: Text(context.t('details')),
        actions: [
          IconButton(
            tooltip: context.t('refresh'),
            onPressed: () => setState(() => revision++),
            icon: const Icon(Icons.refresh),
          ),
        ],
      ),
      body: AsyncPanel<Lesson>(
        identity: widget.id,
        revision: revision,
        load: () => d.booking.lesson(widget.id),
        builder: (lesson) {
          final active = [
            LessonStatus.requested,
            LessonStatus.scheduled,
            LessonStatus.confirmed,
          ].contains(lesson.status);
          return ListView(
            padding: const EdgeInsets.all(24),
            children: [
              Text(
                lesson.type.name,
                style: Theme.of(context).textTheme.headlineSmall,
              ),
              Align(
                alignment: AlignmentDirectional.centerStart,
                child: StatusChip(lessonStatusKey(lesson.status)),
              ),
              Text(
                '${d.time.date(lesson.start, language)} · ${d.time.clock(lesson.start, language)} – ${d.time.clock(lesson.end, language)}',
              ),
              Text(context.t('schoolZone', {'value': d.time.location.name})),
              const Divider(),
              ListTile(
                leading: const Icon(Icons.person_outline),
                title: Text(context.t('instructor')),
                subtitle: Text(
                  d.names[lesson.instructorId]?.label ??
                      context.t(
                        lesson.instructorId == null
                            ? 'unassigned'
                            : 'assignedInstructor',
                      ),
                ),
              ),
              ListTile(
                leading: const Icon(Icons.directions_car_outlined),
                title: Text(context.t('vehicle')),
                subtitle: Text(
                  d.names[lesson.vehicleId]?.label ??
                      context.t(
                        lesson.vehicleId == null
                            ? 'unassigned'
                            : 'assignedVehicle',
                      ),
                ),
              ),
              if (lesson.actualStart != null)
                ListTile(
                  leading: const Icon(Icons.timer_outlined),
                  title: Text(context.t('actualTimes')),
                  subtitle: Text(
                    '${d.time.clock(lesson.actualStart!, language)} – ${lesson.actualEnd == null ? '…' : d.time.clock(lesson.actualEnd!, language)}',
                  ),
                ),
              const Divider(),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (active && d.session.can('CANCEL_LESSON'))
                    OutlinedButton.icon(
                      onPressed: () => edit(lesson, 'cancellations'),
                      icon: const Icon(Icons.event_busy_outlined),
                      label: Text(context.t('cancel')),
                    ),
                  if (active && d.session.can('RESCHEDULE_LESSON'))
                    OutlinedButton.icon(
                      onPressed: () => edit(lesson, 'reschedules'),
                      icon: const Icon(Icons.update),
                      label: Text(context.t('reschedule')),
                    ),
                  if (active &&
                      (d.session.can('CANCEL_LESSON') ||
                          d.session.can('RESCHEDULE_LESSON')))
                    OutlinedButton(
                      onPressed: () => edit(lesson, 'change'),
                      child: Text(context.t('requestChange')),
                    ),
                  if (active && d.session.can('SCHEDULE_LESSON'))
                    OutlinedButton(
                      onPressed: () => edit(
                        lesson,
                        lesson.status == LessonStatus.requested
                            ? 'schedule'
                            : 'assignments',
                      ),
                      child: Text(context.t('assignment')),
                    ),
                  if (lesson.status == LessonStatus.scheduled &&
                      d.session.can('CONFIRM_LESSON'))
                    FilledButton(
                      onPressed: () => edit(lesson, 'confirmations'),
                      child: Text(context.t('confirmBooking')),
                    ),
                  if (lesson.status == LessonStatus.confirmed &&
                      d.session.can('DECLARE_ABSENCE'))
                    OutlinedButton(
                      onPressed: () => edit(lesson, 'absences'),
                      child: Text(context.t('absence')),
                    ),
                  if (active && d.session.can('ARBITRATE'))
                    OutlinedButton.icon(
                      onPressed: () async {
                        await Navigator.push(
                          context,
                          MaterialPageRoute<void>(
                            builder: (_) => Scaffold(
                              appBar: AppBar(
                                title: Text(context.t('assisted')),
                              ),
                              body: BookingSearchPage(
                                reassignmentLesson: lesson,
                              ),
                            ),
                          ),
                        );
                        if (mounted) setState(() => revision++);
                      },
                      icon: const Icon(Icons.auto_fix_high),
                      label: Text(context.t('assisted')),
                    ),
                  if (d.session.studentId == lesson.studentId ||
                      (d.session.instructorId != null &&
                          d.session.instructorId == lesson.instructorId))
                    OutlinedButton.icon(
                      onPressed: () => Navigator.push(
                        context,
                        MaterialPageRoute<void>(
                          builder: (_) => SessionPage(
                            lessonId: lesson.id,
                            studentId: lesson.studentId,
                          ),
                        ),
                      ),
                      icon: const Icon(Icons.qr_code_2_outlined),
                      label: Text(context.t('ux.openSession')),
                    )
                  else if (d.onLessonSession != null &&
                      d.session.can('RUN_LESSON'))
                    OutlinedButton(
                      onPressed: () => d.onLessonSession!(context, lesson.id),
                      child: Text(context.t('lessonActionLink')),
                    ),
                ],
              ),
            ],
          );
        },
      ),
    );
  }
}
