import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/config/resource_directory.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/pages/lesson_detail_page.dart';
import '../../domain/entities/planning_models.dart';

class FlashOffersPage extends StatefulWidget {
  const FlashOffersPage({super.key});
  @override
  State<FlashOffersPage> createState() => _FlashOffersPageState();
}

class _FlashOffersPageState extends State<FlashOffersPage> {
  String? studentId;
  int revision = 0;
  Timer? timer;
  final List<FlashOffer> published = [];
  @override
  void initState() {
    super.initState();
    timer = Timer.periodic(const Duration(seconds: 1), (_) {
      if (mounted) setState(() {});
    });
  }

  @override
  void dispose() {
    timer?.cancel();
    super.dispose();
  }

  Future<void> claim(FlashOffer offer) async {
    final d = M2Scope.of(context);
    bool consent = false;
    final result = await showCommand<Lesson>(
      context,
      title: context.t('acceptOffer'),
      fields: (ctx, locked) => FormField<bool>(
        initialValue: false,
        validator: (_) => consent ? null : ctx.t('consentFlash'),
        builder: (state) => Column(
          children: [
            Text(ctx.t('reviewNote')),
            CheckboxListTile(
              contentPadding: EdgeInsets.zero,
              value: consent,
              title: Text(ctx.t('consentFlash')),
              onChanged: locked
                  ? null
                  : (v) {
                      consent = v ?? false;
                      state.didChange(consent);
                    },
            ),
            if (state.hasError)
              Text(
                state.errorText!,
                style: TextStyle(color: Theme.of(ctx).colorScheme.error),
              ),
          ],
        ),
      ),
      prepare: () {
        final key = newCommandId(), student = studentId!;
        return () => d.booking.claimFlash(offer.id, student, true, key);
      },
    );
    if (result != null && mounted) {
      ScaffoldMessenger.of(context)
          .showSnackBar(SnackBar(content: Text(context.t('bookingSuccess'))));
      await Navigator.push(
        context,
        MaterialPageRoute<void>(
          builder: (_) => LessonDetailPage(id: result.id),
        ),
      );
    }
    if (mounted) setState(() => revision++);
  }

  Future<void> publish() async {
    final d = M2Scope.of(context);
    BookingCatalog catalog;
    try {
      catalog = await loadBookingCatalog(d);
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(
          context,
        ).showSnackBar(SnackBar(content: Text(context.t(failureKey(error)))));
      }
      return;
    }
    if (!mounted) return;
    String? type, instructor, vehicle;
    DateTime start = d.api.serverNow.add(const Duration(hours: 4));
    final offer = await showCommand<FlashOffer>(
      context,
      title: context.t('publishFlash'),
      fields: (ctx, locked) => StatefulBuilder(
        builder: (ctx, update) => Column(
          children: [
            ResourceField(
              label: ctx.t('type'),
              options: catalog.types
                  .map((t) => ResourceOption(t.id, t.name))
                  .toList(),
              value: type,
              enabled: !locked,
              changed: (v) => update(() => type = v),
            ),
            ResourceField(
              label: ctx.t('instructor'),
              options: catalog.instructors,
              value: instructor,
              enabled: !locked,
              changed: (v) => update(() => instructor = v),
            ),
            ResourceField(
              label: ctx.t('vehicle'),
              options: catalog.vehicles,
              value: vehicle,
              enabled: !locked,
              changed: (v) => update(() => vehicle = v),
            ),
            SchoolDateField(
              value: start,
              withTime: true,
              enabled: !locked,
              changed: (v) => update(() => start = v),
            ),
          ],
        ),
      ),
      prepare: () {
        final key = newCommandId(),
            selectedType = type!,
            selectedInstructor = instructor!,
            selectedVehicle = vehicle!,
            time = start;
        return () => d.planning.publishFlash(
          selectedType,
          selectedInstructor,
          selectedVehicle,
          time,
          key,
        );
      },
    );
    if (offer != null) published.add(offer);
    if (mounted) setState(() => revision++);
  }

  Future<void> cancelPublished(FlashOffer offer) async {
    final d = M2Scope.of(context);
    final result = await showCommand<FlashOffer>(
      context,
      title: context.t('cancel'),
      fields: (ctx, locked) => Text(ctx.t('confirmLeave')),
      prepare: () {
        final key = newCommandId();
        return () => d.planning.cancelFlash(offer.id, key);
      },
    );
    if (result != null) published.removeWhere((f) => f.id == offer.id);
    if (mounted) setState(() => revision++);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    studentId ??= d.session.studentId;
    return ListenableBuilder(
      listenable: Listenable.merge([d.realtime, d.state]),
      builder: (context, child) => ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Row(
            children: [
              Expanded(
                child: Text(
                  context.t('flash'),
                  style: Theme.of(context).textTheme.headlineSmall,
                ),
              ),
              IconButton(
                tooltip: context.t('refresh'),
                onPressed: () => setState(() => revision++),
                icon: const Icon(Icons.refresh),
              ),
            ],
          ),
          if (d.session.can('SCHEDULE_LESSON'))
            FilledButton.icon(
              onPressed: publish,
              icon: const Icon(Icons.bolt),
              label: Text(context.t('publishFlash')),
            ),
          if (d.session.studentId == null)
            AsyncPanel<List<ResourceOption>>(
              load: d.students,
              builder: (list) => ResourceField(
                label: context.t('student'),
                options: list,
                value: studentId,
                changed: (v) => setState(() => studentId = v),
              ),
            ),
          for (final offer in published)
            Card(
              child: ListTile(
                title: Text(
                  '${d.time.date(offer.start, language)} · ${d.time.clock(offer.start, language)}',
                ),
                subtitle: Text(context.t(offer.status)),
                trailing: TextButton(
                  onPressed: () => cancelPublished(offer),
                  child: Text(context.t('cancel')),
                ),
              ),
            ),
          if (studentId != null)
            AsyncPanel<List<FlashOffer>>(
              identity: studentId!,
              revision: revision + d.realtime.revision,
              load: () => d.planning.offers(studentId!),
              builder: (offers) {
                final visible = offers
                    .where((f) => !d.state.ignored(f.id))
                    .toList();
                return Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    if (visible.isEmpty)
                      Padding(
                        padding: const EdgeInsets.all(24),
                        child: Text(context.t('empty')),
                      ),
                    for (final offer in visible)
                      Builder(
                        builder: (context) {
                          final remaining = offer.deadline.difference(
                                d.api.serverNow,
                              ),
                              expired =
                                  !remaining.isNegative &&
                                      remaining.inMilliseconds > 0
                                  ? false
                                  : true;
                          final value =
                              '${remaining.isNegative ? 0 : remaining.inMinutes}:${remaining.isNegative ? '00' : (remaining.inSeconds % 60).toString().padLeft(2, '0')}';
                          return Card(
                            child: Padding(
                              padding: const EdgeInsets.all(16),
                              child: Column(
                                crossAxisAlignment: CrossAxisAlignment.stretch,
                                children: [
                                  const Align(
                                    alignment: AlignmentDirectional.centerStart,
                                    child: Icon(
                                      Icons.bolt,
                                      color: Colors.orange,
                                    ),
                                  ),
                                  Text(
                                    '${d.time.date(offer.start, language)} · ${d.time.clock(offer.start, language)} – ${d.time.clock(offer.end, language)}',
                                    style: Theme.of(context)
                                        .textTheme
                                        .titleMedium,
                                  ),
                                  Text(
                                    d.names[offer.instructorId]?.label ??
                                        context.t('assignedInstructor'),
                                  ),
                                  Text(
                                    expired
                                        ? context.t('expired')
                                        : offer.invitationExpiresAt == null
                                        ? context.t('offerDeadline', {
                                            'value': d.time.clock(
                                              offer.expiresAt,
                                              language,
                                            ),
                                          })
                                        : context.t('expires', {
                                            'value': value,
                                          }),
                                  ),
                                  if (offer.invitationExpiresAt == null)
                                    Text(context.t('invitationDeadlineNote')),
                                  if (d.session.can('CONFIRM_LESSON'))
                                    FilledButton(
                                      onPressed: expired
                                          ? null
                                          : () => claim(offer),
                                      child: Text(context.t('acceptOffer')),
                                    ),
                                  TextButton(
                                    onPressed: () =>
                                        d.state.ignoreOffer(offer.id),
                                    child: Text(context.t('ignoreOffer')),
                                  ),
                                  Text(context.t('declineHint')),
                                ],
                              ),
                            ),
                          );
                        },
                      ),
                  ],
                );
              },
            ),
        ],
      ),
    );
  }
}
