import 'package:material_ui/material_ui.dart';

import 'core/api_client.dart';
import 'core/config/app_config.dart';
import 'core/config/session_bridge.dart';
import 'core/config/resource_directory.dart';
import 'core/config/school_time.dart';
import 'core/config/m1_wiring.dart';
import 'core/config/m2_dependencies.dart';
import 'features/booking/data/datasources/booking_remote.dart';
import 'features/booking/data/repositories/http_booking_repository.dart';
import 'features/planning/data/datasources/planning_remote.dart';
import 'features/planning/data/repositories/http_planning_repository.dart';
import 'features/planning/data/datasources/planning_socket.dart';
import 'features/planning/data/datasources/native_calendar_files.dart';
import 'planning_app.dart';
import 'features/auth/data/datasources/http_api_transport.dart';
import 'features/auth/data/datasources/secure_session_store.dart';
import 'features/auth/presentation/pages/login_page.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  final config = AppConfig.environment(), sessions = SessionBridge();
  final api = EduDriveApi(baseUrl: config.apiUrl, headers: sessions.headers);
  final m1 = M1Wiring(
    http: HttpApiTransport(baseUrl: config.apiUrl),
    store: SecureSessionStore(),
    bridge: sessions,
  );
  await m1.restore();
  runApp(
    EduDrivePlanningApp(
      sessions: sessions,
      signIn: (context, languageMenu) => LoginPage(auth: m1.auth, actions: [languageMenu]),
      composeM1: m1.compose,
      onSignOut: m1.logout.call,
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
