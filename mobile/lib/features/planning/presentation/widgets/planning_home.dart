import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/m4_api.dart';
import '../../../../core/routing/planning_routes.dart';
import '../../../../core/routing/m1_routes.dart';
import '../../../../core/theme/app_theme.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/workspace/workspace_pages.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import '../../../dashboard/data/repositories/http_dashboard_repository.dart';
import '../../../dashboard/presentation/pages/dashboard_page.dart';
import '../../../exams/presentation/pages/readiness_page.dart';
import '../../../notifications/data/repositories/http_notifications_repository.dart';
import '../../../pedagogy/presentation/pages/session_page.dart';
import '../../data/datasources/planning_socket.dart';

class PlanningHome extends StatelessWidget {
  const PlanningHome({super.key, this.role, this.onNotifications});
  final UserRole? role;
  final VoidCallback? onNotifications;

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final m1 = M1Scope.maybeOf(context);
    final student = d.session.studentId;
    final instructor = d.session.instructorId;
    final day = d.time.dayStart(d.api.serverNow);
    final locale = Localizations.localeOf(context).languageCode;
    final date = d.time.date(day, locale);
    final canBook = planningRouteAllowed(d.session, '/booking/new');
    final canView = planningRouteAllowed(d.session, '/planning/calendar');
    final isBackOffice = role?.isBackOffice == true;
    final api = M4Api(d.api);
    final dashboard = HttpDashboardRepository(api);
    final numbers = NumberFormat.decimalPattern(locale);

    return ListView(
      padding: const EdgeInsets.fromLTRB(20, 14, 20, 24),
      children: [
        _Briefing(
          name: d.session.displayName,
          day: date,
          role: role,
          realtime: d.realtime,
          primary: canBook && role != UserRole.admin
              ? _Action(
                  label: 'newBooking',
                  icon: Icons.add_rounded,
                  open: () => Navigator.pushNamed(context, '/booking/new'),
                )
              : instructor != null && canView
              ? _Action(
                  label: 'calendar',
                  icon: Icons.calendar_month_outlined,
                  open: () =>
                      Navigator.pushNamed(context, '/planning/calendar'),
                )
              : null,
        ),
        const SizedBox(height: EduSpace.section),
        if (canView && (student != null || instructor != null)) ...[
          SectionHeader(
            context.t(instructor == null ? 'ux.nextLesson' : 'ux.today'),
          ),
          ListenableBuilder(
            listenable: d.realtime,
            builder: (context, _) => AsyncPanel<List<Lesson>>(
              identity: (day, student, instructor),
              revision: d.realtime.revision,
              load: () => d.booking.lessons(
                CalendarQuery(
                  start: day,
                  end: d.time.addDays(day, instructor == null ? 14 : 1),
                  studentId: student,
                  instructorId: instructor,
                ),
              ),
              builder: (entries) {
                final active =
                    entries
                        .where(
                          (l) =>
                              l.status != LessonStatus.cancelled &&
                              l.status != LessonStatus.absent,
                        )
                        .toList()
                      ..sort((a, b) => a.start.compareTo(b.start));
                final upcoming = active.where(
                  (l) =>
                      l.end.isAfter(d.api.serverNow) &&
                      l.status != LessonStatus.completed,
                );
                final rows = instructor == null ? upcoming.take(1) : active;
                if (rows.isEmpty) {
                  return AppCard(
                    child: EmptyState(
                      context.t(
                        instructor == null ? 'ux.noUpcoming' : 'ux.noToday',
                      ),
                      icon: Icons.event_available_outlined,
                      action: canBook
                          ? TextButton(
                              onPressed: () =>
                                  Navigator.pushNamed(context, '/booking/new'),
                              child: Text(context.t('newBooking')),
                            )
                          : null,
                    ),
                  );
                }
                return Column(
                  children: [
                    for (final lesson in rows)
                      LessonCard(
                        lesson,
                        onTap: () {
                          if (instructor != null) {
                            Navigator.push(
                              context,
                              MaterialPageRoute<void>(
                                builder: (_) => SessionPage(
                                  lessonId: lesson.id,
                                  studentId: lesson.studentId,
                                ),
                              ),
                            );
                          } else {
                            Navigator.pushNamed(
                              context,
                              '/booking/lessons/${lesson.id}',
                            );
                          }
                        },
                      ),
                  ],
                );
              },
            ),
          ),
          const SizedBox(height: EduSpace.section),
        ],
        if (student != null && m1 != null) ...[
          MetricGrid(
            cards: [
              AsyncPanel(
                load: () async => (await m1.myPackage(),),
                builder: (record) => MetricCard(
                  label: context.t(
                    record.$1 == null ? 'ux.noPackage' : 'ux.packageBalance',
                  ),
                  icon: Icons.account_balance_wallet_outlined,
                  value: record.$1 == null
                      ? '—'
                      : context.t('minutes', {
                          'value': numbers.format(record.$1!.availableMinutes),
                        }),
                  onTap: () => Navigator.pushNamed(context, '/packages/mine'),
                ),
              ),
              AsyncPanel<dynamic>(
                load: () => d.api.request(
                  'GET',
                  '/api/v1/exams/students/$student/readiness',
                ),
                builder: (model) => MetricCard(
                  label: context.t('ux.readiness'),
                  icon: Icons.insights_outlined,
                  value: model['score'] is num
                      ? NumberFormat.percentPattern(locale)
                            .format((model['score'] as num) / 100)
                      : '—',
                  onTap: () => Navigator.push(
                    context,
                    MaterialPageRoute<void>(
                      builder: (_) => ReadinessPage(studentId: student),
                    ),
                  ),
                ),
              ),
            ],
          ),
          const SizedBox(height: EduSpace.section),
        ],
        if (isBackOffice) ...[
          SectionHeader(
            context.t(role == UserRole.admin ? 'ux.pilot' : 'ux.today'),
          ),
          MetricGrid(
            cards: [
              AsyncPanel<dynamic>(
                load: () => dashboard.get('/api/dashboard/activity', {
                  'from': d.time.dayQuery(d.time.local(day)),
                  'to': d.time.dayQuery(d.time.local(day)),
                }),
                builder: (data) => MetricCard(
                  label: context.t('ux.todayLessons'),
                  icon: Icons.event_note_outlined,
                  value: numbers.format(data['lessonsToday'] as num),
                  onTap: () =>
                      Navigator.pushNamed(context, '/planning/calendar'),
                ),
              ),
              if (role == UserRole.secretary)
                AsyncPanel(
                  load: d.booking.pendingChanges,
                  builder: (items) => MetricCard(
                    label: context.t('ux.pending'),
                    icon: Icons.rule_folder_outlined,
                    value: numbers.format(items.length),
                    onTap: () =>
                        Navigator.pushNamed(context, '/booking/changes'),
                  ),
                )
              else
                AsyncPanel<dynamic>(
                  load: () => dashboard.get('/api/dashboard/fleet'),
                  builder: (data) => MetricCard(
                    label: context.t('ux.fleetAvailable'),
                    icon: Icons.directions_car_outlined,
                    value: numbers.format(data['available'] as num),
                  ),
                ),
            ],
          ),
          const SizedBox(height: EduSpace.section),
        ],
        if (canView || isBackOffice) ...[
          SectionHeader(context.t('ux.quick')),
          Wrap(
            spacing: EduSpace.sm,
            runSpacing: EduSpace.sm,
            children: [
              for (final (path, icon) in [
                ('/planning/calendar', Icons.calendar_month_outlined),
                if (student != null) ('/planning/flash', Icons.bolt_outlined),
                if (instructor != null)
                  ('/planning/periods', Icons.event_available_outlined),
                if (isBackOffice) ('/booking/changes', Icons.rule_outlined),
              ])
                if (planningRouteAllowed(d.session, path))
                  OutlinedButton.icon(
                    onPressed: () => Navigator.pushNamed(context, path),
                    icon: Icon(icon),
                    label: Text(context.t(planningRouteTitle(path))),
                  ),
              if (m1 != null &&
                  m1RouteAllowed(role, '/admin/students/new', m1.permissions))
                OutlinedButton.icon(
                  onPressed: () =>
                      Navigator.pushNamed(context, '/admin/students/new'),
                  icon: const Icon(Icons.person_add_alt_outlined),
                  label: Text(context.t('m1.route.newStudent')),
                ),
              if (role == UserRole.admin)
                OutlinedButton.icon(
                  onPressed: () => Navigator.push(
                    context,
                    MaterialPageRoute<void>(
                      builder: (context) => AppScaffold(
                        title: Text(context.t('ux.reports')),
                        body: DashboardPage(api: dashboard),
                      ),
                    ),
                  ),
                  icon: const Icon(Icons.insert_chart_outlined),
                  label: Text(context.t('ux.reports')),
                ),
            ],
          ),
        ],
        if (student != null &&
            m1 != null &&
            planningRouteAllowed(d.session, '/planning/flash')) ...[
          const SizedBox(height: EduSpace.section),
          SectionHeader(context.t('flash')),
          AsyncPanel(
            revision: d.realtime.revision,
            load: () => d.planning.offers(student),
            builder: (offers) => AppCard(
              onTap: () => Navigator.pushNamed(context, '/planning/flash'),
              child: Row(
                children: [
                  Icon(
                    offers.isEmpty ? Icons.bolt_outlined : Icons.bolt_rounded,
                    color: Theme.of(context).colorScheme.secondary,
                  ),
                  const SizedBox(width: 12),
                  Expanded(
                    child: Text(
                      offers.isEmpty
                          ? context.t('ux.noFlash')
                          : '${d.time.date(offers.first.start, locale)} · ${d.time.clock(offers.first.start, locale)}',
                    ),
                  ),
                  const Icon(Icons.chevron_right),
                ],
              ),
            ),
          ),
        ],
        if (onNotifications != null && m1 != null) ...[
          const SizedBox(height: EduSpace.section),
          SectionHeader(
            context.t('ux.notifications'),
            action: TextButton(
              onPressed: onNotifications,
              child: Text(context.t('view')),
            ),
          ),
          AsyncPanel<dynamic>(
            load: () =>
                HttpNotificationsRepository(api).get('/api/notifications'),
            builder: (payload) {
              final unread = (payload as List).whereType<Map>().where(
                (item) => item['readAt'] == null,
              );
              if (unread.isEmpty) {
                return AppCard(child: Text(context.t('ux.noNotifications')));
              }
              return AppCard(
                onTap: onNotifications,
                child: Column(
                  children: [
                    for (final item in unread.take(2))
                      ListTile(
                        dense: true,
                        contentPadding: EdgeInsets.zero,
                        leading: Icon(
                          Icons.notifications_none,
                          color: Theme.of(context).colorScheme.secondary,
                        ),
                        title: Text(
                          item['title']?.toString() ?? '',
                          maxLines: 2,
                          overflow: TextOverflow.ellipsis,
                        ),
                        subtitle: Text(
                          item['body']?.toString() ?? '',
                          maxLines: 2,
                          overflow: TextOverflow.ellipsis,
                        ),
                      ),
                  ],
                ),
              );
            },
          ),
        ],
      ],
    );
  }
}

class _Action {
  const _Action({required this.label, required this.icon, required this.open});
  final String label;
  final IconData icon;
  final VoidCallback open;
}

class _Briefing extends StatelessWidget {
  const _Briefing({
    required this.name,
    required this.day,
    required this.role,
    required this.realtime,
    required this.primary,
  });
  final String name, day;
  final UserRole? role;
  final PlanningRealtime realtime;
  final _Action? primary;

  @override
  Widget build(BuildContext context) => Container(
    width: double.infinity,
    decoration: BoxDecoration(
      color: EduColors.navy,
      borderRadius: BorderRadius.circular(23),
    ),
    padding: const EdgeInsets.all(EduSpace.page),
    child: Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Wrap(
          spacing: 10,
          runSpacing: 6,
          children: [
            Text(
              context.t(roleLabel(role)),
              style: const TextStyle(
                color: Color(0xff9be2d1),
                fontWeight: FontWeight.w700,
              ),
            ),
            Text(day, style: const TextStyle(color: Color(0xffd6e5f5))),
          ],
        ),
        const SizedBox(height: EduSpace.sm),
        Text(
          context.t('welcome', {'name': name}),
          style: Theme.of(context).textTheme.headlineMedium
              ?.copyWith(color: Colors.white),
        ),
        const SizedBox(height: EduSpace.md),
        ListenableBuilder(
          listenable: realtime,
          builder: (context, _) => Wrap(
            spacing: 7,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Icon(
                realtime.state == PlanningConnectionState.connected
                    ? Icons.cloud_done_outlined
                    : Icons.cloud_off_outlined,
                size: 16,
                color: const Color(0xff9be2d1),
              ),
              Text(
                context.t(switch (realtime.state) {
                  PlanningConnectionState.connected => 'realtimeLive',
                  PlanningConnectionState.retrying ||
                  PlanningConnectionState.connecting => 'realtimeRetry',
                  _ => 'realtimeOffline',
                }),
                style: const TextStyle(color: Color(0xffd6e5f5)),
              ),
            ],
          ),
        ),
        if (primary case final action?) ...[
          const SizedBox(height: EduSpace.lg),
          FilledButton.icon(
            onPressed: action.open,
            icon: Icon(action.icon),
            style: FilledButton.styleFrom(
              backgroundColor: const Color(0xffa8ecdb),
              foregroundColor: EduColors.navy,
              minimumSize: const Size(48, 48),
            ),
            label: Text(context.t(action.label)),
          ),
        ],
      ],
    ),
  );
}
