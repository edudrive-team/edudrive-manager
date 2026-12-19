import 'package:material_ui/material_ui.dart';

import '../config/m2_dependencies.dart';
import '../config/resource_directory.dart';
import '../localization/app_strings.dart';
import 'command_dialog.dart';
import '../../features/booking/domain/entities/booking_models.dart';

class BookingCatalog {
  const BookingCatalog(
    this.types,
    this.students,
    this.instructors,
    this.vehicles,
  );
  final List<LessonType> types;
  final List<ResourceOption> students, instructors, vehicles;
}

Future<BookingCatalog> loadBookingCatalog(M2Dependencies d) async {
  final result = await Future.wait<dynamic>([
    d.booking.types(),
    d.students(),
    d.instructors(),
    d.vehicles(),
  ]);
  return BookingCatalog(
    result[0] as List<LessonType>,
    result[1] as List<ResourceOption>,
    result[2] as List<ResourceOption>,
    result[3] as List<ResourceOption>,
  );
}

class ResourceField extends StatelessWidget {
  const ResourceField({
    super.key,
    required this.label,
    required this.options,
    required this.value,
    required this.changed,
    this.optional = false,
    this.enabled = true,
  });
  final String label;
  final List<ResourceOption> options;
  final String? value;
  final ValueChanged<String?> changed;
  final bool optional, enabled;
  @override
  Widget build(BuildContext context) => Padding(
    padding: const EdgeInsets.symmetric(vertical: 6),
    child: DropdownButtonFormField<String>(
      key: ValueKey('$label:$value'),
      initialValue: options.any((o) => o.id == value) ? value : null,
      isExpanded: true,
      decoration: InputDecoration(labelText: label),
      items: [
        if (optional)
          DropdownMenuItem(value: '', child: Text(context.t('all'))),
        ...options.map(
          (o) => DropdownMenuItem(
            value: o.id,
            child: Text(
              o.subtitle == null ? o.label : '${o.label} · ${o.subtitle}',
              overflow: TextOverflow.ellipsis,
            ),
          ),
        ),
      ],
      onChanged: enabled ? (v) => changed(v == '' ? null : v) : null,
      validator: optional ? null : (v) => requiredText(context, v),
    ),
  );
}

class SchoolDateField extends StatelessWidget {
  const SchoolDateField({
    super.key,
    required this.value,
    required this.changed,
    this.labelKey = 'date',
    this.enabled = true,
    this.withTime = false,
  });
  final DateTime value;
  final ValueChanged<DateTime> changed;
  final String labelKey;
  final bool enabled, withTime;
  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context),
        language = Localizations.localeOf(context).languageCode;
    final local = d.time.local(value);
    return Padding(
      padding: const EdgeInsets.symmetric(vertical: 6),
      child: OutlinedButton.icon(
        onPressed: !enabled
            ? null
            : () async {
                final picked = await showDatePicker(
                  context: context,
                  initialDate: DateTime(local.year, local.month, local.day),
                  firstDate: DateTime(2000),
                  lastDate: DateTime(2100),
                );
                if (picked == null || !context.mounted) return;
                TimeOfDay time = TimeOfDay(
                  hour: local.hour,
                  minute: local.minute,
                );
                if (withTime) {
                  final result = await showTimePicker(
                    context: context,
                    initialTime: time,
                  );
                  if (result == null) return;
                  time = result;
                }
                changed(
                  d.time.atTime(
                    picked,
                    withTime ? time.hour : 0,
                    withTime ? time.minute : 0,
                  ),
                );
              },
        icon: Icon(withTime ? Icons.schedule : Icons.calendar_today_outlined),
        label: Text(
          '${context.t(labelKey)} · ${d.time.date(value, language)}${withTime ? ' · ${d.time.clock(value, language)}' : ''}',
        ),
      ),
    );
  }
}

Widget sectionSpace() => const SizedBox(height: 12);
