import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/documents.dart';
import '../../domain/entities/school.dart';
import '../widgets/account_fields.dart';
import '../widgets/license_category_switches.dart';
import '../widgets/meeting_points_editor.dart';

/// Administrateur : coordonnées, horaires, pièces obligatoires et seuils d'alerte de l'école.
class SchoolSettingsPage extends StatelessWidget {
  const SchoolSettingsPage({super.key});

  @override
  Widget build(BuildContext context) => M1AsyncView<SchoolSettings>(
        load: M1Scope.of(context).manageSettings.current,
        builder: (context, settings, reload) =>
            _SettingsForm(key: ValueKey(settings.version), settings: settings, reload: reload),
      );
}

/// Jours de relance saisis (« 0, 3, 7 ») ; vide : aucune relance ; null : saisie refusée.
List<int>? parseReminderDays(String text) {
  if (text.trim().isEmpty) return const [];
  final days = [for (final part in text.split(',')) int.tryParse(part.trim())];
  if (days.length > 5 || days.toSet().length != days.length || days.any((d) => d == null || d < 0 || d > 90)) {
    return null;
  }
  return days.cast<int>()..sort();
}

class _SettingsForm extends StatefulWidget {
  const _SettingsForm({super.key, required this.settings, required this.reload});
  final SchoolSettings settings;
  final Future<void> Function() reload;

  @override
  State<_SettingsForm> createState() => _SettingsFormState();
}

class _SettingsFormState extends State<_SettingsForm> {
  static const _maxRangesPerDay = 4;

  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  late final name = TextEditingController(text: widget.settings.name),
      address = TextEditingController(text: widget.settings.address),
      phone = TextEditingController(text: widget.settings.phone),
      email = TextEditingController(text: widget.settings.email),
      lowBalance = TextEditingController(text: '${widget.settings.lowBalanceMinutes}'),
      expiring = TextEditingController(text: '${widget.settings.expiringWithinDays}'),
      reminders = TextEditingController(text: widget.settings.reminderDays.join(', '));
  late List<MeetingPoint> meetingPoints = widget.settings.meetingPoints;
  late final WeeklyHours hours = {
    for (var day = 1; day <= 7; day++) day: [...?widget.settings.openingHours[day]],
  };
  late final Set<DocumentType> required = {...widget.settings.requiredDocuments};

  @override
  void dispose() {
    controller.dispose();
    for (final c in [name, address, phone, email, lowBalance, expiring, reminders]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<ClockTime?> _time(String help, TimeOfDay initial) async {
    final t = await showTimePicker(context: context, initialTime: initial, helpText: help);
    return t == null ? null : ClockTime(t.hour, t.minute);
  }

  Future<void> _addRange(int day) async {
    final opens = await _time(context.t('m1.settings.opens'), const TimeOfDay(hour: 8, minute: 0));
    if (opens == null || !mounted) return;
    final closes = await _time(context.t('m1.settings.closes'), const TimeOfDay(hour: 12, minute: 0));
    if (closes == null || !mounted) return;
    final ranges = hours[day]!;
    final overlaps = ranges.any((r) => opens.compareTo(r.closes) < 0 && r.opens.compareTo(closes) < 0);
    if (closes.compareTo(opens) <= 0 || overlaps || ranges.length >= _maxRangesPerDay) {
      ScaffoldMessenger.of(context)
        ..clearSnackBars()
        ..showSnackBar(SnackBar(content: Text(context.t('m1.settings.rangeInvalid'))));
      return;
    }
    setState(() => ranges
      ..add(TimeRange(opens, closes))
      ..sort((a, b) => a.opens.compareTo(b.opens)));
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final settings = M1Scope.of(context).manageSettings, messenger = ScaffoldMessenger.of(context);
    final done = context.t('m1.saved');
    final ok = await controller.run(() => settings.update(
          widget.settings,
          SettingsChanges(
            name: name.text.trim(),
            address: textOrNull(address),
            phone: textOrNull(phone),
            email: textOrNull(email),
            openingHours: hours,
            requiredDocuments: required,
            lowBalanceMinutes: int.parse(lowBalance.text),
            expiringWithinDays: int.parse(expiring.text),
            meetingPoints: meetingPoints,
            reminderDays: parseReminderDays(reminders.text)!,
          ),
        ));
    if (!ok) return;
    messenger.showSnackBar(SnackBar(content: Text(done)));
    await widget.reload();
  }

  Widget _title(String key) => Padding(
        padding: const EdgeInsets.only(top: 24, bottom: 8),
        child: Text(context.t(key), style: Theme.of(context).textTheme.titleMedium),
      );

  Widget _number(TextEditingController field, String label, int max) => TextFormField(
        controller: field,
        readOnly: controller.busy,
        keyboardType: TextInputType.number,
        inputFormatters: [FilteringTextInputFormatter.digitsOnly],
        decoration: InputDecoration(labelText: context.t(label)),
        validator: (v) {
          final n = int.tryParse(v ?? '');
          return n == null || n > max ? context.t('m1.error.number', {'min': '0', 'max': '$max'}) : null;
        },
      );

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final idle = !controller.busy;
          // Tous les champs restent montés : Form.validate ignore ceux qu'une ListView a détruits.
          return Form(
            key: form,
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(context.t('m1.settings.identity'), style: Theme.of(context).textTheme.titleMedium),
                  TextFormField(
                    controller: name,
                    readOnly: !idle,
                    maxLength: 150,
                    decoration: InputDecoration(labelText: context.t('m1.settings.name')),
                    validator: requiredField(context),
                  ),
                  TextFormField(
                    controller: address,
                    readOnly: !idle,
                    maxLength: 255,
                    decoration: InputDecoration(labelText: context.t('m1.settings.address')),
                  ),
                  PhoneField(controller: phone, enabled: idle),
                  const SizedBox(height: 12),
                  EmailField(controller: email, enabled: idle),
                  _title('m1.settings.hours'),
                  for (var day = 1; day <= 7; day++) _day(day, idle),
                  _title('m1.settings.meetingPoints'),
                  MeetingPointsEditor(
                    points: meetingPoints,
                    onChanged: idle ? (v) => setState(() => meetingPoints = v) : null,
                  ),
                  _title('m1.settings.documents'),
                  for (final type in DocumentType.values.where((t) => t != DocumentType.other))
                    CheckboxListTile(
                      contentPadding: EdgeInsets.zero,
                      title: Text(context.t('m1.documentType.${type.name}')),
                      value: required.contains(type),
                      onChanged: idle
                          ? (on) => setState(() => on! ? required.add(type) : required.remove(type))
                          : null,
                    ),
                  _title('m1.settings.alerts'),
                  _number(lowBalance, 'm1.settings.lowBalance', 6000),
                  const SizedBox(height: 12),
                  _number(expiring, 'm1.settings.expiring', 365),
                  const SizedBox(height: 12),
                  TextFormField(
                    controller: reminders,
                    readOnly: !idle,
                    textDirection: TextDirection.ltr,
                    decoration: InputDecoration(
                      labelText: context.t('m1.settings.reminderDays'),
                      helperText: context.t('m1.settings.reminderDaysHint'),
                      helperMaxLines: 3,
                    ),
                    validator: (v) =>
                        parseReminderDays(v ?? '') == null ? context.t('m1.settings.reminderDaysInvalid') : null,
                  ),
                  AuthSubmit(controller: controller, label: context.t('m1.save'), onPressed: submit),
                  if (controller.failure?.code == 'STALE_VERSION')
                    TextButton(onPressed: widget.reload, child: Text(context.t('m1.reload'))),
                  const Divider(height: 40),
                  Text(context.t('m1.settings.categories'), style: Theme.of(context).textTheme.titleMedium),
                  const LicenseCategorySwitches(),
                ],
              ),
            ),
          );
        },
      );

  Widget _day(int day, bool idle) {
    final label = context.t('m1.day.$day'), ranges = hours[day]!;
    return Row(
      key: ValueKey('day-$day'),
      children: [
        SizedBox(width: 96, child: Text(label)),
        Expanded(
          child: ranges.isEmpty
              ? Text(context.t('m1.settings.closed'))
              : Wrap(
                  spacing: 8,
                  children: [
                    for (final r in ranges)
                      InputChip(
                        label: Text('${r.opens} – ${r.closes}', textDirection: TextDirection.ltr),
                        onDeleted: idle ? () => setState(() => ranges.remove(r)) : null,
                      ),
                  ],
                ),
        ),
        IconButton(
          tooltip: context.t('m1.settings.addRange', {'day': label}),
          icon: const Icon(Icons.add),
          onPressed: idle ? () => _addRange(day) : null,
        ),
      ],
    );
  }
}
