import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../domain/entities/booking_models.dart';

String lessonStatusKey(LessonStatus status) => switch (status) {
  LessonStatus.requested => 'REQUESTED',
  LessonStatus.scheduled => 'SCHEDULED',
  LessonStatus.confirmed => 'CONFIRMED',
  LessonStatus.inProgress => 'IN_PROGRESS',
  LessonStatus.completed => 'COMPLETED',
  LessonStatus.cancelled => 'CANCELLED',
  LessonStatus.absent => 'ABSENT',
  LessonStatus.unknown => 'UNKNOWN',
};

class StatusChip extends StatelessWidget {
  const StatusChip(this.status, {super.key});
  final String status;
  @override
  Widget build(BuildContext context) {
    final tone = switch (status) {
      'CONFIRMED' ||
      'APPROVED' ||
      'COMPLETED' ||
      'FULFILLED' => StatusTone.good,
      'CANCELLED' || 'REJECTED' || 'ABSENT' => StatusTone.error,
      'SCHEDULED' || 'IN_PROGRESS' => StatusTone.neutral,
      _ => StatusTone.warning,
    };
    return AppStatusChip(context.t(status), tone: tone);
  }
}

class LessonCard extends StatelessWidget {
  const LessonCard(this.lesson, {super.key, required this.onTap});
  final Lesson lesson;
  final VoidCallback onTap;
  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    return Card(
      child: InkWell(
        borderRadius: BorderRadius.circular(12),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(16),
          child: Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Container(
                padding: const EdgeInsets.symmetric(
                  horizontal: 10,
                  vertical: 8,
                ),
                decoration: BoxDecoration(
                  color: Theme.of(context).colorScheme.secondaryContainer,
                  borderRadius: BorderRadius.circular(12),
                ),
                child: Column(
                  children: [
                    Text(
                      d.time.clock(lesson.start, language),
                      style: Theme.of(context).textTheme.titleLarge,
                    ),
                    Text(d.time.clock(lesson.end, language)),
                  ],
                ),
              ),
              const SizedBox(width: 16),
              Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      lesson.type.name,
                      style: Theme.of(context).textTheme.titleMedium,
                    ),
                    Text(
                      '${d.time.date(lesson.start, language)} · ${context.t('minutes', {'value': '${lesson.type.durationMinutes}'})}',
                    ),
                    Text(
                      d.session.instructorId != null
                          ? d.names[lesson.studentId]?.label ??
                                context.t('ux.learnerNumber', {
                                  'value': lesson.studentId.split('-').last,
                                })
                          : d.names[lesson.instructorId]?.label ??
                                context.t(
                                  lesson.instructorId == null
                                      ? 'unassigned'
                                      : 'assignedInstructor',
                                ),
                    ),
                    const SizedBox(height: 6),
                    StatusChip(lessonStatusKey(lesson.status)),
                  ],
                ),
              ),
              const Icon(Icons.chevron_right),
            ],
          ),
        ),
      ),
    );
  }
}
