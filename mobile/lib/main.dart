import 'package:material_ui/material_ui.dart';

import 'core/api_client.dart';
import 'core/config/app_config.dart';
import 'core/config/session_bridge.dart';
import 'core/config/resource_directory.dart';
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
  final api = EduDriveApi(baseUrl: config.apiUrl, headers: sessions.headers);
  runApp(
    EduDrivePlanningApp(
      sessions: sessions,
      compose: (session) {
        final base = Uri.parse(config.apiUrl);
        final socket = base.replace(
          scheme: base.scheme == 'https' ? 'wss' : 'ws',
          path: '/ws/planning',
          query: null,
          fragment: null,
        );
        return M2Dependencies(
          booking: HttpBookingRepository(BookingRemote(api)),
          planning: HttpPlanningRepository(PlanningRemote(api)),
          directory: const UnconnectedDirectory(),
          session: session,
          time: SchoolTime(config.schoolZone),
          api: api,
          realtime: PlanningRealtime(uri: socket, headers: sessions.headers),
          files: NativeCalendarFiles(),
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
