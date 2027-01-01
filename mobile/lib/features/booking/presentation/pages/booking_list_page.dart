import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/routing/planning_routes.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../domain/entities/booking_drafts.dart';
import '../../domain/entities/booking_models.dart';
import '../widgets/lesson_card.dart';
import 'lesson_detail_page.dart';

class BookingListPage extends StatefulWidget {
  const BookingListPage({super.key, this.calendar = false});
  final bool calendar;
  @override
  State<BookingListPage> createState() => _BookingListPageState();
}

class _BookingListPageState extends State<BookingListPage> {
  DateTime? date;
  bool weekly = false, global = false;
  String? status, typeId, instructorId, vehicleId;
  int revision = 0;
  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    date ??= d.time.dayStart(d.time.local(d.api.serverNow));
    final days = widget.calendar ? (weekly ? 7 : 1) : 30;
    final local = d.time.local(date!);
    final start = widget.calendar && weekly
        ? d.time.addDays(date!, -(local.weekday - 1))
        : d.time.dayStart(local);
    final end = d.time.addDays(start, days);
    final scope = d.scope;
    final query = CalendarQuery(
      start: start,
      end: end,
      studentId: global ? null : scope.studentId,
      instructorId: global ? instructorId : scope.instructorId,
      vehicleId: global ? vehicleId : null,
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
                  context.t(widget.calendar ? 'calendar' : 'bookings'),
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
          Text(
            context.t('schoolZone', {'value': d.time.location.name}),
            style: Theme.of(context).textTheme.bodySmall,
          ),
          const SizedBox(height: 10),
          if (widget.calendar)
            SegmentedButton<bool>(
              segments: [
                ButtonSegment(value: false, label: Text(context.t('day'))),
                ButtonSegment(value: true, label: Text(context.t('week'))),
              ],
              selected: {weekly},
              onSelectionChanged: (s) => setState(() => weekly = s.first),
            ),
          Row(
            children: [
              IconButton(
                tooltip: context.t('past'),
                onPressed: () =>
                    setState(() => date = d.time.addDays(date!, -days)),
                icon: const Icon(Icons.chevron_left),
              ),
              Expanded(
                child: SchoolDateField(
                  value: date!,
                  changed: (v) => setState(() => date = v),
                ),
              ),
              IconButton(
                tooltip: context.t('upcoming'),
                onPressed: () =>
                    setState(() => date = d.time.addDays(date!, days)),
                icon: const Icon(Icons.chevron_right),
              ),
            ],
          ),
          if (d.session.can('VIEW_GLOBAL_CALENDAR'))
            SwitchListTile(
              title: Text(context.t('global')),
              value: global,
              onChanged: (v) => setState(() => global = v),
            ),
          if (global)
            ExpansionTile(
              title: Text(context.t('filters')),
              children: [
                AsyncPanel<List<List<ResourceOption>>>(
                  identity: 'global-catalog',
                  load: () => Future.wait([d.instructors(), d.vehicles()]),
                  builder: (resources) => Column(
                    children: [
                      ResourceField(
                        label: context.t('instructor'),
                        optional: true,
                        options: resources[0],
                        value: instructorId,
                        changed: (v) => setState(() => instructorId = v),
                      ),
                      ResourceField(
                        label: context.t('vehicle'),
                        optional: true,
                        options: resources[1],
                        value: vehicleId,
                        changed: (v) => setState(() => vehicleId = v),
                      ),
                    ],
                  ),
                ),
              ],
            ),
          ResourceField(
            label: context.t('status'),
            optional: true,
            options: [
              for (final s in LessonStatus.values)
                ResourceOption(
                  lessonStatusKey(s),
                  context.t(lessonStatusKey(s)),
                ),
            ],
            value: status,
            changed: (v) => setState(() => status = v),
          ),
          AsyncPanel<List<Lesson>>(
            identity:
                '${query.start}:${query.end}:${query.studentId}:${query.instructorId}:${query.vehicleId}',
            revision: revision + d.realtime.revision,
            load: () => d.booking.lessons(query),
            builder: (lessons) {
              final typeOptions = {
                for (final lesson in lessons)
                  lesson.type.id: ResourceOption(
                    lesson.type.id,
                    lesson.type.name,
                  ),
              };
              final visible =
                  lessons
                      .where(
                        (l) =>
                            (status == null ||
                                lessonStatusKey(l.status) == status) &&
                            (typeId == null || l.type.id == typeId),
                      )
                      .toList()
                    ..sort((a, b) => a.start.compareTo(b.start));
              final grouped = <String, List<Lesson>>{};
              final locale = Localizations.localeOf(context).languageCode;
              for (final item in visible) {
                final label = d.time.date(item.start, locale);
                grouped.putIfAbsent(label, () => []).add(item);
              }
              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  ResourceField(
                    label: context.t('type'),
                    optional: true,
                    options: typeOptions.values.toList(),
                    value: typeId,
                    changed: (v) => setState(() => typeId = v),
                  ),
                  if (status != null || typeId != null)
                    Align(
                      alignment: AlignmentDirectional.centerStart,
                      child: TextButton(
                        onPressed: () => setState(() {
                          status = null;
                          typeId = null;
                        }),
                        child: Text(context.t('ux.filtersClear')),
                      ),
                    ),
                  if (visible.isEmpty)
                    EmptyState(
                      context.t('empty'),
                      icon: Icons.event_available_outlined,
                      action: planningRouteAllowed(d.session, '/booking/new')
                          ? TextButton(
                              onPressed: () =>
                                  Navigator.pushNamed(context, '/booking/new'),
                              child: Text(context.t('newBooking')),
                            )
                          : null,
                    ),
                  for (final group in grouped.entries) ...[
                    const SizedBox(height: 14),
                    SectionHeader(group.key),
                    for (final lesson in group.value)
                      LessonCard(
                        lesson,
                        onTap: () async {
                          await Navigator.push(
                            context,
                            MaterialPageRoute<void>(
                              builder: (_) => LessonDetailPage(id: lesson.id),
                            ),
                          );
                          if (mounted) setState(() => revision++);
                        },
                      ),
                  ],
                ],
              );
            },
          ),
        ],
      ),
    );
  }
}
