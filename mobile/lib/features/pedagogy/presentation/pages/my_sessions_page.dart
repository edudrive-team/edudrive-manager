import 'package:material_ui/material_ui.dart';

import '../../data/offline_queue.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../booking/domain/entities/booking_drafts.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import 'session_page.dart';

class MySessionsPage extends StatelessWidget {
  const MySessionsPage({super.key});

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final today = d.time.dayStart(d.time.local(d.api.serverNow));
    return Scaffold(
      appBar: AppBar(
  title: const Text('Mes séances'),
  actions: [
    IconButton(
      icon: const Icon(Icons.sync),
      onPressed: () async {
        final messenger = ScaffoldMessenger.of(context);
        final left = await OfflineQueue(d.session.actorId).flush(d.api);

        messenger.showSnackBar(
          SnackBar(content: Text('En attente : $left')),
        );
      },
    ),
  ],
),
      body: AsyncPanel<List<Lesson>>(
        load: () => d.booking.lessons(
          CalendarQuery(
            start: d.time.addDays(today, -7),
            end: d.time.addDays(today, 14),
            studentId: d.scope.studentId,
            instructorId: d.scope.instructorId,
          ),
        ),
        builder: (lessons) => ListView(
          children: [
            if (lessons.isEmpty) const Text('Aucune séance.'),
            for (final lesson in lessons)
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
      ),
    );
  }
}