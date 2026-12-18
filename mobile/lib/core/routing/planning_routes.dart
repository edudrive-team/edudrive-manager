import 'package:material_ui/material_ui.dart';

import '../config/m2_dependencies.dart';
import '../config/session_bridge.dart';
import '../errors/api_failure.dart';
import '../localization/app_strings.dart';
import '../widgets/async_panel.dart';
import '../../features/booking/presentation/pages/booking_search_page.dart';
import '../../features/booking/presentation/pages/booking_list_page.dart';
import '../../features/booking/presentation/pages/lesson_detail_page.dart';
import '../../features/booking/presentation/pages/lesson_types_page.dart';
import '../../features/booking/presentation/pages/change_requests_page.dart';
import '../../features/planning/presentation/pages/instructor_periods_page.dart';
import '../../features/planning/presentation/pages/waitlist_page.dart';
import '../../features/planning/presentation/pages/flash_offers_page.dart';
import '../../features/planning/presentation/pages/practical_exams_page.dart';
import '../../features/planning/presentation/pages/calendar_export_page.dart';

const planningPaths = <String, List<String>>{
  '/booking/new': ['REQUEST_LESSON'],
  '/booking/lessons': ['VIEW_LESSON', 'VIEW_CALENDAR', 'VIEW_GLOBAL_CALENDAR'],
  '/booking/types': ['MANAGE_TYPES'],
  '/booking/changes': ['CANCEL_LESSON', 'RESCHEDULE_LESSON', 'ARBITRATE'],
  '/planning/calendar': ['VIEW_CALENDAR', 'VIEW_GLOBAL_CALENDAR'],
  '/planning/periods': [
    'MANAGE_AVAILABILITY',
    'REQUEST_LEAVE',
    'APPROVE_LEAVE',
  ],
  '/planning/waitlist': ['REQUEST_LESSON', 'SCHEDULE_LESSON'],
  '/planning/flash': ['CONFIRM_LESSON', 'SCHEDULE_LESSON'],
  '/planning/exams': ['VIEW_CALENDAR', 'VIEW_GLOBAL_CALENDAR'],
  '/planning/export': ['VIEW_CALENDAR', 'VIEW_GLOBAL_CALENDAR'],
};
bool planningRouteAllowed(MemberSession? session, String path) {
  if (session == null) return false;
  if (path.startsWith('/booking/lessons/')) return session.can('VIEW_LESSON');
  return planningPaths[path]?.any(session.can) ?? false;
}

String planningRouteTitle(String path) => switch (path) {
  '/booking/new' => 'newBooking',
  '/booking/lessons' => 'bookings',
  '/booking/types' => 'types',
  '/booking/changes' => 'arbitration',
  '/planning/calendar' => 'calendar',
  '/planning/periods' => 'availability',
  '/planning/waitlist' => 'waitlist',
  '/planning/flash' => 'flash',
  '/planning/exams' => 'exams',
  '/planning/export' => 'exportIcs',
  _ => 'details',
};
Widget planningRoutePage(String path) => switch (path) {
  '/booking/new' => const BookingSearchPage(),
  '/booking/lessons' => const BookingListPage(),
  '/booking/types' => const LessonTypesPage(),
  '/booking/changes' => const ChangeRequestsPage(),
  '/planning/calendar' => const BookingListPage(calendar: true),
  '/planning/periods' => const InstructorPeriodsPage(),
  '/planning/waitlist' => const WaitlistPage(),
  '/planning/flash' => const FlashOffersPage(),
  '/planning/exams' => const PracticalExamsPage(),
  '/planning/export' => const CalendarExportPage(),
  _ => LessonDetailPage(id: path.split('/').last),
};
Route<void> planningRoute(
  RouteSettings settings,
  M2Dependencies? dependencies,
) {
  final path = settings.name ?? '';
  if (!planningRouteAllowed(dependencies?.session, path)) {
    return MaterialPageRoute<void>(
      settings: settings,
      builder: (context) => Scaffold(
        appBar: AppBar(title: Text(context.t('planning'))),
        body: const Center(
          child: ErrorPanel(error: ApiFailure(403, 'ACCESS_DENIED')),
        ),
      ),
    );
  }
  return MaterialPageRoute<void>(
    settings: settings,
    builder: (context) {
      if (path.startsWith('/booking/lessons/')) return planningRoutePage(path);
      return Scaffold(
        appBar: AppBar(title: Text(context.t(planningRouteTitle(path)))),
        body: planningRoutePage(path),
      );
    },
  );
}
