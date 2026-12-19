import 'package:material_ui/material_ui.dart';

import 'core/api_client.dart';
import 'core/config/app_config.dart';
import 'core/config/session_bridge.dart';
import 'core/config/connected_directory.dart';
import 'core/config/account_login.dart';
import 'features/auth/data/datasources/http_api_transport.dart';
import 'features/auth/data/datasources/session_store.dart';
import 'features/auth/data/datasources/authorized_transport.dart';
import 'features/auth/data/datasources/auth_remote_data_source.dart';
import 'features/auth/data/repositories/auth_repository_impl.dart';
import 'features/auth/domain/entities/user_role.dart';
import 'features/administration/data/datasources/administration_remote_data_sources.dart';
import 'features/packages/data/datasources/package_remote_data_source.dart';
import 'core/errors/api_failure.dart';
import 'core/config/school_time.dart';
import 'core/config/m2_dependencies.dart';
import 'features/booking/data/datasources/booking_remote.dart';
import 'features/booking/data/repositories/http_booking_repository.dart';
import 'features/planning/data/datasources/planning_remote.dart';
import 'features/planning/data/repositories/http_planning_repository.dart';
import 'features/planning/data/datasources/planning_socket.dart';
import 'features/planning/data/datasources/native_calendar_files.dart';
import 'planning_app.dart';
import 'features/communication/presentation/pages/communication_page.dart';
import 'features/dashboard/presentation/pages/dashboard_page.dart';
import 'features/fleet/presentation/pages/fleet_page.dart';
import 'features/notifications/presentation/pages/notifications_page.dart';

void main() {
  WidgetsFlutterBinding.ensureInitialized();
  final config = AppConfig.environment(), sessions = SessionBridge();
  final http = HttpApiTransport(baseUrl: config.apiUrl);
  final store = InMemorySessionStore();
  late final AuthRemoteDataSource remote;
  late final AuthRepositoryImpl auth;
  final authorized = AuthorizedTransport(
    inner: http,
    store: store,
    refresh: (token) => remote.refresh(token),
    onSessionChanged: (s) => auth.notifySessionChanged(s),
  );
  remote = AuthRemoteDataSource(public: http, authorized: authorized);
  auth = AuthRepositoryImpl(remote: remote, store: store);
  auth.sessionChanges.listen((s) {
    if (s == null) {
      sessions.disconnect();
      return;
    }
    final user = s.user, staff = user.role.isBackOffice;
    if (sessions.session?.actorId == user.id &&
        sessions.session?.can('MANAGE_TYPES') == staff &&
        (sessions.session?.studentId != null) ==
            (user.role == UserRole.student)) {
      return;
    }
    sessions.connect(
      MemberSession(
        actorId: user.id,
        displayName: '${user.firstName} ${user.lastName}',
        studentId: user.role == UserRole.student ? user.id : null,
        instructorId: user.role == UserRole.instructor ? user.id : null,
        permissions: {
          'VIEW_TYPES',
          'VIEW_LESSON',
          'VIEW_CALENDAR',
          if (staff || user.role == UserRole.student) ...{
            'REQUEST_LESSON',
            'CONFIRM_LESSON',
            'CANCEL_LESSON',
            'RESCHEDULE_LESSON',
          },
          if (staff || user.role == UserRole.instructor) ...{
            'RUN_LESSON',
            'DECLARE_ABSENCE',
            'MANAGE_AVAILABILITY',
            'REQUEST_LEAVE',
          },
          if (staff) ...{
            'MANAGE_TYPES',
            'SCHEDULE_LESSON',
            'ARBITRATE',
            'OVERRIDE_BALANCE',
            'APPROVE_LEAVE',
            'VIEW_GLOBAL_CALENDAR',
          },
        },
      ),
      () async {
        final current = await authorized.currentValidSession();
        if (current == null || current.user.id != user.id) {
          throw const ApiFailure(401, 'AUTHENTICATION_REQUIRED');
        }
        return {'Authorization': 'Bearer ${current.accessToken}'};
      },
    );
  });
  late EduDriveApi api;
  runApp(
    EduDrivePlanningApp(
      sessions: sessions,
      login: AccountLogin(auth),
      logout: auth.logout,
      staffPage: (_) => HomePage(api: api),
      compose: (session) {
        Future<Map<String,String>> headers() async {
          if (!identical(sessions.session, session)) {
            throw const ApiFailure(401, 'AUTHENTICATION_REQUIRED');
          }
          final result = await sessions.headers();
          if (!identical(sessions.session, session)) {
            throw const ApiFailure(401, 'AUTHENTICATION_REQUIRED');
          }
          return result;
        }
        final scopedApi = EduDriveApi(baseUrl: config.apiUrl, headers: headers);
        api = scopedApi;
        final base = Uri.parse(config.apiUrl);
        final socket = base.replace(
          scheme: base.scheme == 'https' ? 'wss' : 'ws',
          path: '/ws/planning',
          query: null,
          fragment: null,
        );
        return M2Dependencies(
          booking: HttpBookingRepository(BookingRemote(scopedApi)),
          planning: HttpPlanningRepository(PlanningRemote(scopedApi)),
          directory: ConnectedDirectory(
            session,
            AccountAdminRemoteDataSource(authorized),
            PackageRemoteDataSource(authorized),
            scopedApi,
          ),
          session: session,
          time: SchoolTime(config.schoolZone),
          api: scopedApi,
          realtime: PlanningRealtime(uri: socket, headers: headers),
          files: NativeCalendarFiles(),
          onDispose: scopedApi.close,
        );
      },
    ),
  );
}

class EduDriveApp extends StatelessWidget {
  const EduDriveApp({super.key, required this.api});
  final EduDriveApi api;

  @override
  Widget build(BuildContext context) => MaterialApp(
    title: 'EduDrive Manager',
    theme: ThemeData(
      colorSchemeSeed: const Color(0xff146b62),
      useMaterial3: true,
    ),
    home: HomePage(api: api),
  );
}

class HomePage extends StatefulWidget {
  const HomePage({super.key, required this.api});
  final EduDriveApi api;
  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  int index = 0;
  @override
  Widget build(BuildContext context) {
    final pages = <Widget>[
      DashboardPage(api: widget.api),
      FleetPage(api: widget.api),
      NotificationsPage(api: widget.api),
      CommunicationPage(api: widget.api),
    ];
    return Scaffold(
      appBar: AppBar(title: const Text('EduDrive Manager')),
      body: SafeArea(child: pages[index]),
      bottomNavigationBar: NavigationBar(
        selectedIndex: index,
        onDestinationSelected: (value) => setState(() => index = value),
        destinations: const [
          NavigationDestination(
            icon: Icon(Icons.space_dashboard_outlined),
            label: 'Tableau de bord',
          ),
          NavigationDestination(
            icon: Icon(Icons.directions_car_outlined),
            label: 'Flotte',
          ),
          NavigationDestination(
            icon: Icon(Icons.notifications_outlined),
            label: 'Notifications',
          ),
          NavigationDestination(
            icon: Icon(Icons.forum_outlined),
            label: 'Communication',
          ),
        ],
      ),
    );
  }
}
