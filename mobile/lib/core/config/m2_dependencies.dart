import 'package:material_ui/material_ui.dart';

import '../network/api_transport.dart';
import '../../features/booking/domain/repositories/booking_repository.dart';
import '../../features/planning/domain/repositories/planning_repository.dart';
import '../../features/planning/domain/repositories/calendar_file.dart';
import '../../features/planning/data/datasources/planning_socket.dart';
import '../../features/planning/presentation/state/planning_state.dart';
import 'resource_directory.dart';
import 'session_bridge.dart';
import 'school_time.dart';

class M2Dependencies {
  M2Dependencies({
    required this.booking,
    required this.planning,
    required this.directory,
    required this.session,
    required this.time,
    required this.api,
    required this.realtime,
    required this.files,
    this.onLessonSession,
    this.onDispose,
    this.testLabel = false,
  });
  final BookingRepository booking;
  final PlanningRepository planning;
  final ResourceDirectory directory;
  final MemberSession session;
  final SchoolTime time;
  final ApiTransport api;
  final PlanningRealtime realtime;
  final CalendarFiles files;
  final void Function(BuildContext, String lessonId)? onLessonSession;
  final bool testLabel;
  final VoidCallback? onDispose;
  bool _disposed = false;
  final PlanningState state = PlanningState();
  final Map<String, ResourceOption> names = {};
  Future<List<ResourceOption>> instructors() async {
    final result = await directory.instructors();
    if (!_disposed) {
      for (final item in result) {
        names[item.id] = item;
      }
    }
    return result;
  }

  Future<List<ResourceOption>> vehicles() async {
    final result = await directory.vehicles();
    if (!_disposed) {
      for (final item in result) {
        names[item.id] = item;
      }
    }
    return result;
  }

  Future<List<ResourceOption>> students() async {
    if (session.studentId != null) {
      return [ResourceOption(session.studentId!, session.displayName)];
    }
    final result = await directory.students();
    if (!_disposed) {
      for (final item in result) {
        names[item.id] = item;
      }
    }
    return result;
  }

  CalendarScope get scope => CalendarScope(
    studentId: session.studentId,
    instructorId: session.studentId == null ? session.instructorId : null,
  );
  void dispose() {
    if (_disposed) return;
    _disposed = true;
    state.dispose();
    realtime.dispose();
    names.clear();
    onDispose?.call();
  }
}

class CalendarScope {
  const CalendarScope({this.studentId, this.instructorId});
  final String? studentId, instructorId;
}

class M2Scope extends InheritedWidget {
  const M2Scope({super.key, required this.dependencies, required super.child});
  final M2Dependencies dependencies;
  static M2Dependencies of(BuildContext context) =>
      context.dependOnInheritedWidgetOfExactType<M2Scope>()!.dependencies;
  @override
  bool updateShouldNotify(M2Scope old) => dependencies != old.dependencies;
}
