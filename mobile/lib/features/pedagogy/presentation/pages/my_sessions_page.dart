import 'package:material_ui/material_ui.dart';

import '../../data/offline_queue.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import 'session_page.dart';

class MySessionsPage extends StatefulWidget {
  const MySessionsPage({super.key, this.embedded = false});
  final bool embedded;

  @override
  State<MySessionsPage> createState() => _MySessionsPageState();
}

class _MySessionsPageState extends State<MySessionsPage> {
  bool syncing = false;
  int revision = 0;

  Future<void> sync(M2Dependencies d) async {
    setState(() => syncing = true);
    try {
      final left = await OfflineQueue(d.session.actorId).flush(d.api);
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(context.t('ux.syncPending', {'value': '$left'})),
        ),
      );
      setState(() => revision++);
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(SnackBar(content: Text(context.t(failureKey(error)))));
      }
    } finally {
      if (mounted) setState(() => syncing = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final today = d.time.dayStart(d.api.serverNow);
    final instructor = d.session.instructorId != null;
    final content = Column(
      children: [
        if (instructor)
          Padding(
            padding: const EdgeInsets.fromLTRB(20, 12, 20, 4),
            child: Align(
              alignment: AlignmentDirectional.centerStart,
              child: OutlinedButton.icon(
                onPressed: syncing ? null : () => sync(d),
                icon: const Icon(Icons.sync),
                label: Text(context.t('ux.sync')),
              ),
            ),
          ),
        Expanded(
          child: ListenableBuilder(
            listenable: d.realtime,
            builder: (context, _) => AsyncPanel<List<Lesson>>(
              identity: today,
              revision: revision + d.realtime.revision,
              load: () => d.booking.lessons(
                CalendarQuery(
                  start: d.time.addDays(today, -7),
                  end: d.time.addDays(today, 14),
                  studentId: d.scope.studentId,
                  instructorId: d.scope.instructorId,
                ),
              ),
              builder: (lessons) {
                final sorted = [...lessons]
                  ..sort((a, b) => b.start.compareTo(a.start));
                return RefreshIndicator(
                  onRefresh: () async => setState(() => revision++),
                  child: ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    padding: const EdgeInsets.fromLTRB(20, 12, 20, 24),
                    children: [
                      if (sorted.isEmpty)
                        EmptyState(
                          context.t('empty'),
                          icon: Icons.event_busy_outlined,
                        ),
                      for (final lesson in sorted)
                        LessonCard(
                          lesson,
                          onTap: () => Navigator.push(
                            context,
                            MaterialPageRoute<void>(
                              builder: (_) => SessionPage(
                                lessonId: lesson.id,
                                studentId: lesson.studentId,
                              ),
                            ),
                          ),
                        ),
                    ],
                  ),
                );
              },
            ),
          ),
        ),
      ],
    );
    return widget.embedded
        ? content
        : AppScaffold(
            title: Text(context.t('ux.learningSessions')),
            body: content,
          );
  }
}
