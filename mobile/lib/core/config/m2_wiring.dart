import '../../features/administration/data/datasources/administration_remote_data_sources.dart';
import '../../features/auth/data/datasources/api_transport.dart';
import '../../features/auth/data/datasources/authorized_transport.dart';
import '../../features/booking/data/datasources/booking_remote.dart';
import '../../features/booking/data/repositories/http_booking_repository.dart';
import '../../features/packages/data/datasources/package_remote_data_source.dart';
import '../../features/planning/data/datasources/native_calendar_files.dart';
import '../../features/planning/data/datasources/planning_remote.dart';
import '../../features/planning/data/datasources/planning_socket.dart';
import '../../features/planning/data/repositories/http_planning_repository.dart';
import '../api_client.dart';
import '../errors/api_failure.dart';
import 'app_config.dart';
import 'connected_directory.dart';
import 'm2_dependencies.dart';
import 'school_time.dart';
import 'session_bridge.dart';

M2Dependencies composeM2({
  required AppConfig config,
  required SessionBridge bridge,
  required MemberSession session,
  required AuthorizedTransport authorized,
}) {
  var closed = false;
  bool isCurrent() => !closed && identical(bridge.session, session);

  Future<Map<String, String>> headers() async {
    const denied = ApiFailure(401, 'AUTHENTICATION_REQUIRED');
    if (!isCurrent()) throw denied;
    final result = await bridge.headers();
    if (!isCurrent() || !result.containsKey('Authorization')) throw denied;
    return result;
  }

  final api = EduDriveApi(baseUrl: config.apiUrl, headers: headers);
  final directoryApi = _SessionTransport(
    authorized,
    session.actorId,
    isCurrent,
  );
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
    directory: ConnectedDirectory(
      session: session,
      accounts: AccountAdminRemoteDataSource(directoryApi),
      packages: PackageRemoteDataSource(directoryApi),
      api: directoryApi,
    ),
    session: session,
    time: SchoolTime(config.schoolZone),
    api: api,
    realtime: PlanningRealtime(uri: socket, headers: headers),
    files: NativeCalendarFiles(),
    onDispose: () {
      closed = true;
      api.close();
    },
  );
}

class _SessionTransport implements ApiTransport {
  const _SessionTransport(this.authorized, this.actorId, this.isCurrent);
  final AuthorizedTransport authorized;
  final String actorId;
  final bool Function() isCurrent;

  @override
  Future<ApiResponse> send(ApiRequest request) => authorized.sendForAccount(
    request,
    actorId: actorId,
    isCurrent: isCurrent,
  );
}
