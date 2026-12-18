import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/resource_fields.dart';
import '../../../booking/domain/entities/booking_drafts.dart';

class CalendarExportPage extends StatefulWidget {
  const CalendarExportPage({super.key});
  @override
  State<CalendarExportPage> createState() => _CalendarExportPageState();
}

class _CalendarExportPageState extends State<CalendarExportPage> {
  DateTime? start, end;
  bool busy = false, global = false;
  String? handle;
  Object? error;
  Future<void> download() async {
    if (busy) return;
    final d = M2Scope.of(context);
    setState(() {
      busy = true;
      error = null;
      handle = null;
    });
    try {
      final scope = d.scope;
      final bytes = await d.planning.exportIcs(
        CalendarQuery(
          start: start!,
          end: end!,
          studentId: global ? null : scope.studentId,
          instructorId: global ? null : scope.instructorId,
        ),
      );
      final file = await d.files.save(bytes);
      if (mounted) setState(() => handle = file);
    } catch (failure) {
      if (mounted) setState(() => error = failure);
    }
    if (mounted) setState(() => busy = false);
  }

  Future<void> open(bool share) async {
    if (handle == null || busy) return;
    final d = M2Scope.of(context);
    setState(() => busy = true);
    try {
      if (share) {
        await d.files.share(handle!);
      } else if (!await d.files.open(handle!) && mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(context.t('noCalendarApp'))));
      }
    } catch (failure) {
      if (mounted) setState(() => error = failure);
    }
    if (mounted) setState(() => busy = false);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    start ??= d.time.dayStart(d.time.local(d.api.serverNow));
    end ??= d.time.addDays(start!, 7);
    return ListView(
      padding: const EdgeInsets.all(24),
      children: [
        const Icon(Icons.event_note_outlined, size: 56),
        const SizedBox(height: 16),
        Text(
          context.t('exportIcs'),
          style: Theme.of(context).textTheme.headlineSmall,
        ),
        Text(context.t('schoolZone', {'value': d.time.location.name})),
        SchoolDateField(
          value: start!,
          labelKey: 'start',
          enabled: !busy,
          changed: (v) => setState(() {
            start = v;
            handle = null;
          }),
        ),
        SchoolDateField(
          value: end!,
          labelKey: 'end',
          enabled: !busy,
          changed: (v) => setState(() {
            end = v;
            handle = null;
          }),
        ),
        if (d.session.can('VIEW_GLOBAL_CALENDAR'))
          SwitchListTile(
            title: Text(context.t('global')),
            value: global,
            onChanged: busy
                ? null
                : (v) => setState(() {
                    global = v;
                    handle = null;
                  }),
          ),
        FilledButton.icon(
          onPressed: busy ? null : download,
          icon: const Icon(Icons.download_outlined),
          label: Text(context.t('download')),
        ),
        if (busy)
          const Padding(
            padding: EdgeInsets.all(16),
            child: Center(child: CircularProgressIndicator()),
          ),
        if (error != null) ErrorPanel(error: error!, retry: download),
        if (handle != null) ...[
          const SizedBox(height: 16),
          Text(context.t('fileSaved')),
          OutlinedButton.icon(
            onPressed: busy ? null : () => open(true),
            icon: const Icon(Icons.share_outlined),
            label: Text(context.t('share')),
          ),
          OutlinedButton.icon(
            onPressed: busy ? null : () => open(false),
            icon: const Icon(Icons.open_in_new),
            label: Text(context.t('open')),
          ),
        ],
      ],
    );
  }
}
