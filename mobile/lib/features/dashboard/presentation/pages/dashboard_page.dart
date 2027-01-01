import 'dart:io';

import 'package:material_ui/material_ui.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../domain/repositories/dashboard_repository.dart';
import '../../../communication/presentation/widgets/m4_widgets.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/localization/app_strings.dart';

import 'package:intl/intl.dart';

/// Présente les indicateurs par période et propose les exports.
class DashboardPage extends StatefulWidget {
  const DashboardPage({super.key, required this.api});
  final DashboardRepository api;
  @override
  State<DashboardPage> createState() => _DashboardPageState();
}

/// Conserve la période choisie et recharge les indicateurs correspondants.
class _DashboardPageState extends State<DashboardPage> {
  DateTime from = DateTime.now().subtract(const Duration(days: 6)),
      to = DateTime.now();
  int revision = 0;
  String date(DateTime d) => d.toIso8601String().substring(0, 10);
  Map<String, String> get query => {'from': date(from), 'to': date(to)};

  /// Met à jour une borne de la période et recharge les indicateurs.
  Future<void> pick(bool first) async {
    final d = await showDatePicker(
      context: context,
      initialDate: first ? from : to,
      firstDate: DateTime(2000),
      lastDate: DateTime(2100),
    );
    if (d == null || !mounted) return;
    setState(() {
      if (first) {
        from = d;
        if (to.isBefore(from)) to = d;
      } else {
        to = d;
        if (from.isAfter(to)) from = d;
      }
      revision++;
    });
  }

  /// Télécharge le rapport choisi et propose de le partager.
  Future<void> export(String format) async {
    try {
      // Le format sélectionné est transmis avec les bornes de la période.
      final bytes = await widget.api.download('/api/dashboard/reports', {
        ...query,
        'format': format,
      });
      final dir = await getTemporaryDirectory();
      final file = File('${dir.path}/edudrive-activite.$format');
      await file.writeAsBytes(bytes, flush: true);
      if (mounted) {
        await SharePlus.instance.share(ShareParams(files: [XFile(file.path)]));
      }
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(e.toString())));
      }
    }
  }

  @override
  Widget build(BuildContext context) {
    final locale = Localizations.localeOf(context).languageCode;
    final numbers = NumberFormat.decimalPattern(locale);
    final dates = DateFormat.MMMd(locale);
    const metrics = [
      ('activeStudents', 'ux.activeStudents', Icons.people_outline),
      ('lessonsToday', 'ux.todayLessons', Icons.event_note_outlined),
      ('completed', 'ux.completed', Icons.task_alt_outlined),
      ('planned', 'ux.planned', Icons.calendar_month_outlined),
      ('deliveredMinutes', 'ux.delivered', Icons.timelapse_outlined),
      ('noShowPercent', 'ux.noShow', Icons.event_busy_outlined),
      ('absent', 'ux.absent', Icons.person_off_outlined),
      ('cancelled', 'ux.cancelled', Icons.cancel_outlined),
    ];
    return Column(
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
          child: AppCard(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                SectionHeader(context.t('ux.dateRange')),
                Wrap(
                  spacing: 6,
                  runSpacing: 6,
                  children: [
                    OutlinedButton(
                      onPressed: () => pick(true),
                      child: Text(
                        '${m4t(context, 'from')} ${dates.format(from)}',
                      ),
                    ),
                    OutlinedButton(
                      onPressed: () => pick(false),
                      child: Text('${m4t(context, 'to')} ${dates.format(to)}'),
                    ),
                    PopupMenuButton<String>(
                      tooltip: m4t(context, 'export'),
                      icon: const Icon(Icons.file_download_outlined),
                      onSelected: export,
                      itemBuilder: (_) => [
                        for (final f in ['pdf', 'csv', 'xlsx'])
                          PopupMenuItem(value: f, child: Text(f.toUpperCase())),
                      ],
                    ),
                    IconButton(
                      tooltip: context.t('refresh'),
                      onPressed: () => setState(() => revision++),
                      icon: const Icon(Icons.refresh),
                    ),
                  ],
                ),
              ],
            ),
          ),
        ),
        Expanded(
          child: AsyncPanel<dynamic>(
            revision: revision,
            identity: (from, to),
            load: () => widget.api.get('/api/dashboard/activity', query),
            builder: (a) {
              final days = (a['days'] as List? ?? []).whereType<Map>().toList();
              final max = days.fold<num>(1, (n, d) {
                final count = d['lessons'] as num? ?? 0;
                return count > n ? count : n;
              });
              return ListView(
                padding: const EdgeInsets.fromLTRB(16, 12, 16, 24),
                children: [
                  MetricGrid(
                    cards: [
                      for (final (key, label, icon) in metrics)
                        MetricCard(
                          label: context.t(label),
                          icon: icon,
                          value: a[key] is num
                              ? (key == 'noShowPercent'
                                    ? NumberFormat.percentPattern(locale)
                                          .format((a[key] as num) / 100)
                                    : numbers.format(a[key] as num))
                              : '—',
                        ),
                    ],
                  ),
                  const SizedBox(height: 24),
                  AppCard(
                    child: Column(
                      children: [
                        SectionHeader(context.t('ux.activityTrend')),
                        if (days.isEmpty) EmptyState(context.t('ux.noData')),
                        for (final d in days)
                          ListTile(
                            contentPadding: EdgeInsets.zero,
                            title: Text(
                              dates.format(
                                DateTime.parse(d['date'].toString()),
                              ),
                            ),
                            subtitle: LinearProgressIndicator(
                              value: (d['lessons'] as num? ?? 0) / max,
                              minHeight: 6,
                              borderRadius: BorderRadius.circular(8),
                            ),
                            trailing: Text(
                              numbers.format(d['lessons'] as num? ?? 0),
                            ),
                          ),
                      ],
                    ),
                  ),
                  const SizedBox(height: 24),
                  SectionHeader(context.t('ux.resources')),
                  for (final key in ['vehicles', 'instructors'])
                    for (final r in (a[key] as List? ?? []))
                      Card(
                        child: ListTile(
                          leading: Icon(
                            key == 'vehicles'
                                ? Icons.directions_car_outlined
                                : Icons.person_outline,
                          ),
                          title: Text(
                            context.t(
                              key == 'vehicles' ? 'vehicle' : 'instructor',
                            ),
                          ),
                          subtitle: Text(
                            '${context.t('minutes', {'value': numbers.format(r['plannedMinutes'] as num? ?? 0)})} · ${r['id'].toString().split('-').last}',
                          ),
                          trailing: Text(
                            r['utilizationPercent'] is num
                                ? NumberFormat.percentPattern(locale).format(
                                    (r['utilizationPercent'] as num) / 100,
                                  )
                                : '—',
                          ),
                        ),
                      ),
                ],
              );
            },
          ),
        ),
      ],
    );
  }
}
