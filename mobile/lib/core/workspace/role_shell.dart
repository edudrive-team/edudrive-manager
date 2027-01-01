import 'package:material_ui/material_ui.dart';

import '../../features/auth/domain/entities/user_role.dart';
import '../../features/communication/data/repositories/http_communication_repository.dart';
import '../../features/communication/presentation/pages/communication_page.dart';
import '../../features/dashboard/data/repositories/http_dashboard_repository.dart';
import '../../features/dashboard/presentation/pages/dashboard_page.dart';
import '../../features/exams/presentation/pages/driving_page.dart';
import '../../features/exams/presentation/pages/mock_exam_page.dart';
import '../../features/exams/presentation/pages/practical_result_page.dart';
import '../../features/exams/presentation/pages/readiness_page.dart';
import '../../features/fleet/data/repositories/http_fleet_repository.dart';
import '../../features/fleet/presentation/pages/fleet_page.dart';
import '../../features/notifications/data/repositories/http_notifications_repository.dart';
import '../../features/notifications/presentation/pages/notifications_page.dart';
import '../../features/pedagogy/presentation/pages/badges_page.dart';
import '../../features/pedagogy/presentation/pages/learning_book_page.dart';
import '../../features/pedagogy/presentation/pages/my_sessions_page.dart';
import '../../features/planning/presentation/widgets/planning_home.dart';
import '../config/m1_dependencies.dart';
import '../config/m2_dependencies.dart';
import '../localization/app_strings.dart';
import '../network/m4_api.dart';
import '../routing/m1_routes.dart';
import '../routing/planning_routes.dart';
import '../widgets/app_components.dart';
import 'workspace_pages.dart';

enum _Section {
  home('ux.home', Icons.home_outlined),
  planning('planning', Icons.calendar_month_outlined),
  learn('ux.learning', Icons.school_outlined),
  messages('ux.messages', Icons.chat_bubble_outline),
  profile('ux.profile', Icons.person_outline),
  sessions('ux.sessions', Icons.directions_car_outlined),
  students('ux.students', Icons.people_outline),
  files('ux.files', Icons.folder_open_outlined),
  packages('ux.packages', Icons.account_balance_wallet_outlined),
  manage('ux.management', Icons.settings_outlined),
  pilot('ux.pilot', Icons.dashboard_outlined),
  accounts('ux.accounts', Icons.manage_accounts_outlined),
  fleet('ux.fleet', Icons.directions_car_outlined),
  reports('ux.reports', Icons.insert_chart_outlined);

  const _Section(this.label, this.icon);
  final String label;
  final IconData icon;
}

List<_Section> _sections(UserRole? role) => switch (role) {
  UserRole.student => [
    _Section.home,
    _Section.planning,
    _Section.learn,
    _Section.messages,
    _Section.profile,
  ],
  UserRole.instructor => [
    _Section.home,
    _Section.planning,
    _Section.sessions,
    _Section.students,
    _Section.profile,
  ],
  UserRole.secretary => [
    _Section.home,
    _Section.files,
    _Section.planning,
    _Section.packages,
    _Section.manage,
  ],
  UserRole.admin => [
    _Section.pilot,
    _Section.accounts,
    _Section.fleet,
    _Section.reports,
    _Section.manage,
  ],
  null => [_Section.home, _Section.planning, _Section.profile],
};

class RoleShell extends StatefulWidget {
  const RoleShell({super.key, required this.languageMenu, this.onSignOut});
  final Widget languageMenu;
  final Future<void> Function()? onSignOut;
  @override
  State<RoleShell> createState() => _RoleShellState();
}

class _RoleShellState extends State<RoleShell> {
  int selected = 0;

  UserRole? _role(BuildContext context, M2Dependencies d) =>
      M1Scope.maybeOf(context)?.role ??
      (d.session.studentId != null
          ? UserRole.student
          : d.session.instructorId != null
          ? UserRole.instructor
          : null);

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final role = _role(context, d);
    final sections = _sections(role).where((section) => switch (section) {
      _Section.files => _allowedM1(context, role, '/admin/students'),
      _Section.packages => _allowedM1(context, role, '/admin/packages'),
      _ => true,
    }).toList();
    final current = sections[selected];
    final wide = MediaQuery.sizeOf(context).width >= 760;
    final api = M4Api(d.api);
    final title = current == _Section.home || current == _Section.pilot
        ? const AppBrand()
        : Text(context.t(current.label));
    final page = switch (current) {
      _Section.home || _Section.pilot => PlanningHome(
        role: role,
        onNotifications: () => _messages(context, d, role, api),
      ),
      _Section.planning => _planning(context, d, role),
      _Section.learn => _learning(context, d),
      _Section.messages => _messagePage(d, role, api),
      _Section.profile => AccountPage(
        role: role,
        onSignOut: widget.onSignOut,
        onMessages: () => _messages(context, d, role, api),
        onFleet: role == UserRole.instructor
            ? () => _open(
                context,
                'ux.fleet',
                FleetPage(api: HttpFleetRepository(api), canManage: false),
              )
            : null,
      ),
      _Section.sessions => const MySessionsPage(embedded: true),
      _Section.students => const InstructorStudentsPage(),
      _Section.files => _files(context, role),
      _Section.packages => m1RoutePage('/admin/packages', null),
      _Section.accounts => _accounts(context, role),
      _Section.fleet => FleetPage(api: HttpFleetRepository(api)),
      _Section.reports => DashboardPage(api: HttpDashboardRepository(api)),
      _Section.manage => _management(context, d, role, api),
    };
    return AppScaffold(
      title: title,
      actions: [
        if (current != _Section.messages)
          IconButton(
            tooltip: context.t('ux.notifications'),
            onPressed: () => _messages(context, d, role, api),
            icon: const Icon(Icons.notifications_none_rounded),
          ),
        widget.languageMenu,
        if (role?.isBackOffice == true)
          IconButton(
            key: const Key('workspace-account'),
            tooltip: context.t('ux.myAccount'),
            onPressed: () => _open(
              context,
              'ux.profile',
              AccountPage(
                role: role,
                onSignOut: widget.onSignOut,
                onMessages: () => _messages(context, d, role, api),
              ),
            ),
            icon: const Icon(Icons.account_circle_outlined),
          ),
      ],
      bottomNavigationBar: wide
          ? null
          : NavigationBar(
              height: 68,
              selectedIndex: selected,
              onDestinationSelected: (value) =>
                  setState(() => selected = value),
              destinations: [
                for (final section in sections)
                  NavigationDestination(
                    key: ValueKey('workspace-${section.name}'),
                    icon: Icon(section.icon),
                    label: context.t(section.label),
                  ),
              ],
            ),
      body: Row(
        children: [
          if (wide)
            NavigationRail(
              selectedIndex: selected,
              onDestinationSelected: (value) =>
                  setState(() => selected = value),
              labelType: NavigationRailLabelType.all,
              destinations: [
                for (final section in sections)
                  NavigationRailDestination(
                    icon: Icon(section.icon),
                    label: Text(context.t(section.label)),
                  ),
              ],
            ),
          Expanded(
            child: Center(
              child: ConstrainedBox(
                constraints: const BoxConstraints(maxWidth: 1080),
                child: KeyedSubtree(key: ValueKey(current), child: page),
              ),
            ),
          ),
        ],
      ),
    );
  }

  Widget _planning(
    BuildContext context,
    M2Dependencies d,
    UserRole? role,
  ) => WorkspaceMenu(
    title: 'ux.workspacePlan',
    subtitle: 'ux.workspacePlanBody',
    icon: Icons.calendar_month_outlined,
    groups: [
      [
        _planningLink(context, d, '/booking/new', Icons.add_circle_outline),
        _planningLink(
          context,
          d,
          '/planning/calendar',
          Icons.calendar_month_outlined,
        ),
        _planningLink(
          context,
          d,
          '/booking/lessons',
          Icons.event_note_outlined,
        ),
        _planningLink(
          context,
          d,
          '/booking/changes',
          Icons.swap_horiz_outlined,
        ),
      ].nonNulls.toList(),
      [
        _planningLink(context, d, '/planning/periods', Icons.schedule_outlined),
        _planningLink(
          context,
          d,
          '/planning/waitlist',
          Icons.hourglass_empty_rounded,
        ),
        _planningLink(context, d, '/planning/flash', Icons.bolt_outlined),
        _planningLink(context, d, '/planning/exams', Icons.assignment_outlined),
        _planningLink(
          context,
          d,
          '/planning/export',
          Icons.calendar_today_outlined,
        ),
        if (role?.isBackOffice == true && _allowedM1(context, role, '/admin/students'))
          WorkspaceLink(
            'ux.practicalResult',
            Icons.fact_check_outlined,
            () => _push(context, const PracticalResultPage()),
          ),
      ].nonNulls.toList(),
    ],
  );

  Widget _learning(BuildContext context, M2Dependencies d) {
    final student = d.session.studentId;
    return WorkspaceMenu(
      title: 'ux.learning',
      subtitle: 'ux.learningBody',
      icon: Icons.school_outlined,
      groups: [
        if (student != null)
          [
            WorkspaceLink(
              'ux.learningBook',
              Icons.menu_book_outlined,
              () => _push(context, LearningBookPage(studentId: student)),
            ),
            WorkspaceLink(
              'ux.mock',
              Icons.quiz_outlined,
              () => _push(context, const MockExamPage()),
            ),
            WorkspaceLink(
              'ux.readiness',
              Icons.insights_outlined,
              () => _push(context, ReadinessPage(studentId: student)),
            ),
            WorkspaceLink(
              'ux.driving',
              Icons.assignment_turned_in_outlined,
              () => _push(context, DrivingPage(studentId: student)),
            ),
            WorkspaceLink(
              'ux.badges',
              Icons.military_tech_outlined,
              () => _push(context, BadgesPage(studentId: student)),
            ),
            WorkspaceLink(
              'ux.learningSessions',
              Icons.directions_car_outlined,
              () => _push(context, const MySessionsPage()),
            ),
          ],
      ],
    );
  }

  Widget _files(BuildContext context, UserRole? role) => WorkspaceMenu(
    title: 'ux.files',
    icon: Icons.folder_open_outlined,
    groups: [
      [
        _m1Link(context, role, '/admin/students', Icons.people_outline),
        _m1Link(
          context,
          role,
          '/admin/students/new',
          Icons.person_add_alt_outlined,
        ),
      ].nonNulls.toList(),
    ],
  );

  Widget _accounts(BuildContext context, UserRole? role) => WorkspaceMenu(
    title: 'ux.accounts',
    icon: Icons.manage_accounts_outlined,
    groups: [
      [
        _m1Link(context, role, '/admin/students', Icons.people_outline),
        _m1Link(
          context,
          role,
          '/admin/students/new',
          Icons.person_add_alt_outlined,
        ),
        _m1Link(context, role, '/admin/staff', Icons.badge_outlined),
      ].nonNulls.toList(),
    ],
  );

  Widget _management(
    BuildContext context,
    M2Dependencies d,
    UserRole? role,
    M4Api api,
  ) => WorkspaceMenu(
    title: 'ux.management',
    icon: Icons.settings_outlined,
    groups: [
      [
        _planningLink(context, d, '/booking/types', Icons.category_outlined),
        _m1Link(context, role, '/admin/audit', Icons.history_outlined),
        _m1Link(context, role, '/admin/offers', Icons.price_change_outlined),
        _m1Link(context, role, '/admin/settings', Icons.tune),
        _m1Link(context, role, '/admin/roles', Icons.shield_outlined),
        if (role == UserRole.admin && _allowedM1(context, role, '/admin/students'))
          WorkspaceLink('ux.practicalResult', Icons.fact_check_outlined,
            () => _push(context, const PracticalResultPage())),
        _m1Link(
          context,
          role,
          '/admin/erasure-requests',
          Icons.privacy_tip_outlined,
        ),
        if (role == UserRole.secretary)
          WorkspaceLink(
            'ux.fleet',
            Icons.directions_car_outlined,
            () => _open(
              context,
              'ux.fleet',
              FleetPage(api: HttpFleetRepository(api)),
            ),
          ),
        if (role == UserRole.secretary)
          WorkspaceLink(
            'ux.reports',
            Icons.insert_chart_outlined,
            () => _open(
              context,
              'ux.reports',
              DashboardPage(api: HttpDashboardRepository(api)),
            ),
          ),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/planning/calendar',
            Icons.calendar_month_outlined,
          ),
        if (role == UserRole.admin)
          _planningLink(context, d, '/booking/new', Icons.add_circle_outline),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/booking/lessons',
            Icons.event_note_outlined,
          ),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/booking/changes',
            Icons.swap_horiz_outlined,
          ),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/planning/periods',
            Icons.schedule_outlined,
          ),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/planning/exams',
            Icons.assignment_outlined,
          ),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/planning/waitlist',
            Icons.hourglass_empty_rounded,
          ),
        if (role == UserRole.admin)
          _planningLink(context, d, '/planning/flash', Icons.bolt_outlined),
        if (role == UserRole.admin)
          _planningLink(
            context,
            d,
            '/planning/export',
            Icons.calendar_today_outlined,
          ),
        if (role == UserRole.admin)
          _m1Link(context, role, '/admin/packages', Icons.account_balance_wallet_outlined),
      ].nonNulls.toList(),
      [
        WorkspaceLink(
          'ux.communication',
          Icons.chat_bubble_outline,
          () => _messages(context, d, role, api, conversation: true),
        ),
      ],
    ],
  );

  bool _allowedM1(BuildContext context, UserRole? role, String path) {
    final m1 = M1Scope.maybeOf(context);
    return m1 != null && m1RouteAllowed(role, path, m1.permissions);
  }

  WorkspaceLink? _m1Link(
    BuildContext context,
    UserRole? role,
    String path,
    IconData icon,
  ) => _allowedM1(context, role, path)
      ? WorkspaceLink(
          m1RouteTitle(path),
          icon,
          () => Navigator.pushNamed(context, path),
        )
      : null;

  WorkspaceLink? _planningLink(
    BuildContext context,
    M2Dependencies d,
    String path,
    IconData icon,
  ) => planningRouteAllowed(d.session, path)
      ? WorkspaceLink(
          planningRouteTitle(path),
          icon,
          () => Navigator.pushNamed(context, path),
        )
      : null;

  Widget _messagePage(
    M2Dependencies d,
    UserRole? role,
    M4Api api, {
    bool conversation = false,
  }) => DefaultTabController(
    length: 2,
    initialIndex: conversation ? 1 : 0,
    child: Builder(
      builder: (context) => Column(
        children: [
          TabBar(
            tabs: [
              Tab(text: context.t('ux.notifications')),
              Tab(text: context.t('ux.communication')),
            ],
          ),
          Expanded(
            child: TabBarView(
              children: [
                NotificationsPage(api: HttpNotificationsRepository(api)),
                CommunicationPage(
                  api: HttpCommunicationRepository(api),
                  role: role,
                ),
              ],
            ),
          ),
        ],
      ),
    ),
  );

  void _messages(
    BuildContext context,
    M2Dependencies d,
    UserRole? role,
    M4Api api, {
    bool conversation = false,
  }) => _open(
    context,
    'ux.messages',
    _messagePage(d, role, api, conversation: conversation),
  );

  void _push(BuildContext context, Widget page) =>
      Navigator.of(context).push(MaterialPageRoute<void>(builder: (_) => page));

  void _open(BuildContext context, String title, Widget body) =>
      _push(context, AppScaffold(title: Text(context.t(title)), body: body));
}
