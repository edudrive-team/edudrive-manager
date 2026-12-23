import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/errors/api_failure.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../domain/entities/booking_models.dart';
import '../../domain/entities/booking_drafts.dart';
import '../../domain/usecases/reserve_lesson.dart';
import 'lesson_detail_page.dart';

class BookingReviewPage extends StatefulWidget {
  const BookingReviewPage({
    super.key,
    required this.type,
    required this.slot,
    required this.studentId,
    this.reassignmentLesson,
  });
  final LessonType type;
  final Slot slot;
  final String studentId;
  final Lesson? reassignmentLesson;
  @override
  State<BookingReviewPage> createState() => _BookingReviewPageState();
}

class _BookingReviewPageState extends State<BookingReviewPage> {
  bool busy = false, overdraft = false;
  Object? error;
  Future<Lesson> Function()? operation;
  final explanation = TextEditingController();
  @override
  void dispose() {
    explanation.dispose();
    super.dispose();
  }

  Future<void> confirm() async {
    if (busy) return;
    if (widget.reassignmentLesson != null && explanation.text.trim().isEmpty) {
      setState(() => error = const ApiFailure(400, 'INVALID_REQUEST'));
      return;
    }
    final d = M2Scope.of(context);
    setState(() {
      busy = true;
      error = null;
    });
    try {
      operation ??= () {
        final old = widget.reassignmentLesson;
        if (old != null) {
          final edit = LessonEdit(
            lessonId: old.id,
            version: old.version,
            action: 'REASSIGN',
            start: widget.slot.start,
            instructorId: widget.slot.instructorId,
            vehicleId: widget.slot.vehicleId,
            reason: 'SCHOOL_BREAKDOWN',
            explanation: explanation.text.trim(),
          );
          final key = newCommandId();
          return () async {
            final request = await d.booking.requestChange(edit, key);
            d.state.record(request);
            return d.booking.lesson(old.id);
          };
        }
        final useCase = ReserveLesson(
          d.booking,
          BookingDraft(
            typeId: widget.type.id,
            studentId: widget.studentId,
            start: widget.slot.start,
            instructorId: widget.slot.instructorId,
            vehicleId: widget.slot.vehicleId!,
            allowOverdraft: overdraft,
          ),
          newCommandId(),
        );
        return useCase.call;
      }();
      final lesson = await operation!();
      if (!mounted) return;
      ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text(
            context.t(
              widget.reassignmentLesson == null ? 'bookingSuccess' : 'sent',
            ),
          ),
        ),
      );
      await Navigator.pushReplacement(
        context,
        MaterialPageRoute<void>(
          builder: (_) => LessonDetailPage(id: lesson.id),
        ),
      );
    } catch (failure) {
      if (mounted) {
        setState(() {
          busy = false;
          error = failure;
        });
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    return PopScope(
      canPop: !busy,
      child: Scaffold(
        appBar: AppBar(title: Text(context.t('review'))),
        bottomNavigationBar: SafeArea(
          child: Padding(
            padding: const EdgeInsets.fromLTRB(24, 8, 24, 16),
            child: FilledButton.icon(
              onPressed:
                  busy || (error is ApiFailure && (error as ApiFailure).stale)
                  ? null
                  : confirm,
              icon: const Icon(Icons.check),
              label: Text(
                context.t(
                  error == null
                      ? (widget.reassignmentLesson == null
                            ? 'confirmBooking'
                            : 'requestChange')
                      : 'retry',
                ),
              ),
            ),
          ),
        ),
        body: ListView(
          padding: const EdgeInsets.all(24),
          children: [
            const Icon(Icons.event_available_outlined, size: 56),
            const SizedBox(height: 20),
            Text(
              widget.type.name,
              style: Theme.of(context).textTheme.headlineSmall,
            ),
            Text(
              '${d.time.date(widget.slot.start, language)} · ${d.time.clock(widget.slot.start, language)} – ${d.time.clock(widget.slot.end, language)}',
            ),
            const SizedBox(height: 16),
            ListTile(
              leading: const Icon(Icons.badge_outlined),
              title: Text(context.t('student')),
              subtitle: Text(
                d.names[widget.studentId]?.label ??
                    (d.session.studentId == widget.studentId
                        ? d.session.displayName
                        : context.t('student')),
              ),
            ),
            ListTile(
              leading: const Icon(Icons.person_outline),
              title: Text(
                d.names[widget.slot.instructorId]?.label ??
                    context.t('assignedInstructor'),
              ),
            ),
            ListTile(
              leading: const Icon(Icons.directions_car_outlined),
              title: Text(
                d.names[widget.slot.vehicleId]?.label ??
                    context.t('assignedVehicle'),
              ),
            ),
            AsyncPanel<PackageSummaryView>(
              identity: widget.studentId,
              load: () async {
                final value = await d.directory.packageFor(widget.studentId);
                return PackageSummaryView(value?.availableMinutes);
              },
              builder: (value) => Card(
                child: Padding(
                  padding: const EdgeInsets.all(16),
                  child: Text(
                    value.minutes == null
                        ? context.t('packageUnavailable')
                        : '${context.t('package')} · ${context.t('minutes', {'value': '${value.minutes}'})}',
                  ),
                ),
              ),
            ),
            Text(
              context.t(
                widget.reassignmentLesson == null
                    ? 'reviewNote'
                    : 'reviewChange',
              ),
            ),
            if (widget.reassignmentLesson != null)
              TextFormField(
                controller: explanation,
                readOnly: operation != null,
                decoration: InputDecoration(
                  labelText: context.t('explanation'),
                ),
              ),
            if (d.session.can('OVERRIDE_BALANCE') &&
                widget.reassignmentLesson == null)
              CheckboxListTile(
                title: Text(context.t('overdraft')),
                value: overdraft,
                onChanged: operation != null || busy
                    ? null
                    : (v) => setState(() => overdraft = v ?? false),
              ),
            if (error != null) ErrorPanel(error: error!),
            const SizedBox(height: 24),
            if (busy) const Center(child: CircularProgressIndicator()),
          ],
        ),
      ),
    );
  }
}

class PackageSummaryView {
  const PackageSummaryView(this.minutes);
  final int? minutes;
}
