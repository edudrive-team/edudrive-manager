import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../domain/entities/booking_models.dart';
import '../../domain/entities/booking_drafts.dart';
import '../state/async_controller.dart';
import 'booking_review_page.dart';

class BookingSearchPage extends StatefulWidget {
  const BookingSearchPage({super.key, this.reassignmentLesson});
  final Lesson? reassignmentLesson;
  @override
  State<BookingSearchPage> createState() => _BookingSearchPageState();
}

class _Choice {
  const _Choice(this.slot, this.reasons, this.score);
  final Slot slot;
  final List<String> reasons;
  final int? score;
}

class _BookingSearchPageState extends State<BookingSearchPage> {
  final form = GlobalKey<FormState>(),
      results = AsyncController<List<_Choice>>();
  String? typeId, studentId, instructorId, vehicleId;
  int? duration;
  DateTime? date;
  bool smart = true;
  String? _searchedSignature;
  String get signature =>
      "$typeId|$studentId|$instructorId|$vehicleId|$date|$duration|$smart";
  @override
  void initState() {
    super.initState();
    results.addListener(changed);
  }

  void changed() {
    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    results.removeListener(changed);
    results.dispose();
    super.dispose();
  }

  Future<void> search(M2Dependencies d) async {
    if (!(form.currentState?.validate() ?? false) ||
        typeId == null ||
        studentId == null ||
        date == null) {
      return;
    }
    _searchedSignature = signature;
    final query = SlotQuery(
      date: d.time.dayQuery(d.time.local(date!)),
      typeId: typeId!,
      studentId: studentId!,
      instructorId: instructorId,
      vehicleId: vehicleId,
      durationMinutes: duration,
    );
    await results.load(() async {
      if (smart || widget.reassignmentLesson != null) {
        final list = await d.booking.recommendations(
          RecommendationQuery(
            studentId: studentId!,
            typeId: typeId!,
            fromDate: query.date,
            instructors: [instructorId!],
            vehicles: [vehicleId!],
            days: 1,
            limit: 30,
            preferredInstructorId: instructorId,
          ),
          lessonId: widget.reassignmentLesson?.id,
        );
        return list.map((r) => _Choice(r.slot, r.reasons, r.score)).toList();
      }
      return (await d.booking.slots(query))
          .map((s) => _Choice(s, [], null))
          .toList();
    });
  }

  Future<void> openChoice(BookingCatalog catalog, _Choice choice) async {
    final selected = catalog.types.firstWhere(
      (t) => t.id == choice.slot.typeId,
    );
    await Navigator.push(
      context,
      MaterialPageRoute<void>(
        builder: (_) => BookingReviewPage(
          type: selected,
          slot: choice.slot,
          studentId: studentId!,
          reassignmentLesson: widget.reassignmentLesson,
        ),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final assigned = widget.reassignmentLesson;
    date ??= assigned?.start ?? d.time.addDays(d.api.serverNow, 2);
    return AsyncPanel<BookingCatalog>(
      identity: 'catalog',
      load: () => loadBookingCatalog(d),
      builder: (catalog) {
        studentId ??=
            assigned?.studentId ??
            d.session.studentId ??
            (catalog.students.length == 1 ? catalog.students.first.id : null);
        typeId ??= assigned?.type.id;
        final availableTypes = catalog.types
            .where((t) => duration == null || t.durationMinutes == duration)
            .toList();
        final language = Localizations.localeOf(context).languageCode;
        return ListView(
          padding: const EdgeInsets.all(20),
          children: [
            Text(
              context.t(assigned == null ? 'newBooking' : 'assisted'),
              style: Theme.of(context).textTheme.headlineSmall,
            ),
            const SizedBox(height: 8),
            Text(context.t('schoolZone', {'value': d.time.location.name})),
            sectionSpace(),
            Card(
              child: Padding(
                padding: const EdgeInsets.all(16),
                child: Form(
                  key: form,
                  child: Column(
                    crossAxisAlignment: CrossAxisAlignment.stretch,
                    children: [
                      if (d.session.studentId == null)
                        ResourceField(
                          label: context.t('student'),
                          options: catalog.students,
                          value: studentId,
                          enabled: assigned == null,
                          changed: (v) => setState(() => studentId = v),
                        ),
                      Wrap(
                        spacing: 8,
                        children: [
                          for (final minutes in [30, 60, 90])
                            ChoiceChip(
                              label: Text(
                                context.t('minutes', {'value': '$minutes'}),
                              ),
                              selected: duration == minutes,
                              onSelected: assigned == null
                                  ? (selected) => setState(() {
                                      duration = selected ? minutes : null;
                                      typeId = null;
                                    })
                                  : null,
                            ),
                        ],
                      ),
                      ResourceField(
                        label: context.t('type'),
                        options: availableTypes
                            .map(
                              (t) => ResourceOption(
                                t.id,
                                '${t.name} · ${t.durationMinutes} min',
                              ),
                            )
                            .toList(),
                        value: typeId,
                        enabled: assigned == null,
                        changed: (v) => setState(() => typeId = v),
                      ),
                      SchoolDateField(
                        value: date!,
                        changed: (v) => setState(() => date = v),
                      ),
                      ResourceField(
                        label: context.t('instructor'),
                        options: catalog.instructors,
                        value: instructorId,
                        changed: (v) => setState(() => instructorId = v),
                      ),
                      ResourceField(
                        label: context.t('vehicle'),
                        options: catalog.vehicles,
                        value: vehicleId,
                        changed: (v) => setState(() => vehicleId = v),
                      ),
                      if (assigned == null)
                        SwitchListTile(
                          contentPadding: EdgeInsets.zero,
                          title: Text(context.t('recommend')),
                          value: smart,
                          onChanged: (v) => setState(() => smart = v),
                        ),
                      FilledButton.icon(
                        onPressed: results.loading ? null : () => search(d),
                        icon: const Icon(Icons.search),
                        label: Text(context.t('search')),
                      ),
                    ],
                  ),
                ),
              ),
            ),
            const SizedBox(height: 16),
            if (results.loading)
              const Center(child: CircularProgressIndicator()),
            if (results.error != null)
              ErrorPanel(error: results.error!, retry: () => search(d)),
            if (results.data != null && results.data!.isEmpty)
              Padding(
                padding: const EdgeInsets.all(24),
                child: Text(context.t('empty')),
              ),
            for (final choice
                in _searchedSignature == signature
                    ? results.data ?? <_Choice>[]
                    : <_Choice>[])
              Card(
                child: ListTile(
                  leading: const Icon(Icons.schedule),
                  title: Text(
                    '${d.time.clock(choice.slot.start, language)} – ${d.time.clock(choice.slot.end, language)}',
                  ),
                  subtitle: Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        d.names[choice.slot.instructorId]?.label ??
                            context.t('assignedInstructor'),
                      ),
                      if (choice.reasons.isNotEmpty)
                        ExpansionTile(
                          tilePadding: EdgeInsets.zero,
                          title: Text(context.t('recommend')),
                          children: choice.reasons
                              .map(
                                (r) => Padding(
                                  padding: const EdgeInsets.only(bottom: 6),
                                  child: Text(r),
                                ),
                              )
                              .toList(),
                        ),
                    ],
                  ),
                  trailing: FilledButton(
                    onPressed: choice.slot.vehicleId == null
                        ? null
                        : () => openChoice(catalog, choice),
                    child: Text(context.t('choose')),
                  ),
                  onTap: choice.slot.vehicleId == null
                      ? null
                      : () => openChoice(catalog, choice),
                ),
              ),
          ],
        );
      },
    );
  }
}
