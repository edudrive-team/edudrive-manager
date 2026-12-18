import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/routing/planning_routes.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';

class PlanningHome extends StatelessWidget {
  const PlanningHome({super.key});
  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context), scope = d.scope;
    final start = d.time.dayStart(d.time.local(d.api.serverNow));
    return ListenableBuilder(
      listenable: d.realtime,
      builder: (context, child) => ListView(
        padding: const EdgeInsets.all(24),
        children: [
          Container(
            padding: const EdgeInsets.all(24),
            decoration: BoxDecoration(
              color: const Color(0xff163b69),
              borderRadius: BorderRadius.circular(24),
            ),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                const Icon(Icons.route_outlined, color: Colors.white, size: 36),
                const SizedBox(height: 16),
                Text(
                  context.t('welcome', {'name': d.session.displayName}),
                  style: Theme.of(context).textTheme.headlineSmall
                      ?.copyWith(color: Colors.white),
                ),
                const SizedBox(height: 8),
                Text(
                  context.t('overviewSubtitle'),
                  style: const TextStyle(color: Colors.white),
                ),
                if (d.session.can('REQUEST_LESSON'))
                  Padding(
                    padding: const EdgeInsets.only(top: 20),
                    child: FilledButton.tonalIcon(
                      onPressed: () =>
                          Navigator.pushNamed(context, '/booking/new'),
                      icon: const Icon(Icons.add),
                      label: Text(context.t('newBooking')),
                    ),
                  ),
              ],
            ),
          ),
          const SizedBox(height: 24),
          LayoutBuilder(
            builder: (context, constraints) {
              final width = constraints.maxWidth >= 600
                  ? (constraints.maxWidth - 12) / 2
                  : constraints.maxWidth;
              return Wrap(
                spacing: 12,
                runSpacing: 12,
                children: [
                  for (final entry in <(String, IconData)>[
                    ('/planning/calendar', Icons.calendar_month_outlined),
                    ('/planning/waitlist', Icons.playlist_add_check),
                    ('/planning/flash', Icons.bolt_outlined),
                    ('/planning/periods', Icons.event_available_outlined),
                    ('/planning/exams', Icons.assignment_outlined),
                    ('/booking/changes', Icons.rule_outlined),
                  ])
                    if (planningRouteAllowed(d.session, entry.$1))
                      SizedBox(
                        width: width,
                        child: Card(
                          child: ListTile(
                            minVerticalPadding: 18,
                            leading: Icon(
                              entry.$2,
                              color: const Color(0xff163b69),
                            ),
                            title: Text(
                              context.t(planningRouteTitle(entry.$1)),
                            ),
                            trailing: const Icon(Icons.chevron_right),
                            onTap: () => Navigator.pushNamed(context, entry.$1),
                          ),
                        ),
                      ),
                ],
              );
            },
          ),
          const SizedBox(height: 24),
          Text(
            context.t('upcoming'),
            style: Theme.of(context).textTheme.titleLarge,
          ),
          if (d.session.can('VIEW_CALENDAR') ||
              d.session.can('VIEW_GLOBAL_CALENDAR'))
            AsyncPanel<List<Lesson>>(
              revision: d.realtime.revision,
              identity: 'home',
              load: () => d.booking.lessons(
                CalendarQuery(
                  start: start,
                  end: d.time.addDays(start, 7),
                  studentId: scope.studentId,
                  instructorId: scope.instructorId,
                ),
              ),
              builder: (lessons) {
                final next =
                    lessons
                        .where(
                          (l) =>
                              l.end.isAfter(d.api.serverNow) &&
                              l.status != LessonStatus.cancelled,
                        )
                        .toList()
                      ..sort((a, b) => a.start.compareTo(b.start));
                return Column(
                  children: [
                    if (next.isEmpty)
                      Padding(
                        padding: const EdgeInsets.all(24),
                        child: Text(context.t('empty')),
                      ),
                    for (final lesson in next.take(3))
                      LessonCard(
                        lesson,
                        onTap: () => Navigator.pushNamed(
                          context,
                          '/booking/lessons/${lesson.id}',
                        ),
                      ),
                  ],
                );
              },
            ),
        ],
      ),
    );
  }
}
