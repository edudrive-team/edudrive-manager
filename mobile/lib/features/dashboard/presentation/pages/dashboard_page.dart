import 'dart:io';

import 'package:material_ui/material_ui.dart';
import 'package:path_provider/path_provider.dart';
import 'package:share_plus/share_plus.dart';

import '../../domain/repositories/dashboard_repository.dart';
import '../../../communication/presentation/widgets/m4_widgets.dart';
import '../../../../core/widgets/async_panel.dart';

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
  Widget build(BuildContext context) => Column(
    children: [
      Wrap(
        children: [
          TextButton(
            onPressed: () => pick(true),
            child: Text('${m4t(context, 'from')} ${date(from)}'),
          ),
          TextButton(
            onPressed: () => pick(false),
            child: Text('${m4t(context, 'to')} ${date(to)}'),
          ),
          PopupMenuButton<String>(
            tooltip: m4t(context, 'export'),
            onSelected: export,
            itemBuilder: (_) => [
              for (final f in ['pdf', 'csv', 'xlsx'])
                PopupMenuItem(value: f, child: Text(f.toUpperCase())),
            ],
          ),
          IconButton(
            onPressed: () => setState(() => revision++),
            icon: const Icon(Icons.refresh),
          ),
        ],
      ),
      Expanded(
        child: AsyncPanel<dynamic>(
          revision: revision,
          load: () => widget.api.get('/api/dashboard/activity', query),
          builder: (a) {
            // La valeur maximale sert à mettre les barres quotidiennes à la même échelle.
            final days = a['days'] as List? ?? [];
            final max = days.fold<int>(
              1,
              (n, d) => (d['lessons'] as int) > n ? d['lessons'] as int : n,
            );
            return ListView(
              padding: const EdgeInsets.all(12),
              children: [
                Wrap(
                  spacing: 8,
                  runSpacing: 8,
                  children: [
                    for (final key in [
                      'activeStudents',
                      'lessonsToday',
                      'planned',
                      'completed',
                      'cancelled',
                      'absent',
                      'deliveredMinutes',
                      'noShowPercent',
                    ])
                      Chip(
                        label: Text('$key : ${a[key]?.toString() ?? '—'}'),
                      ),
                  ],
                ),
                if (a['heatmap'] is List)
                  DashboardHeatmap(slots: a['heatmap'] as List),
                AsyncPanel<dynamic>(
                  revision: revision,
                  load: () => widget.api.get('/api/dashboard/pedagogy'),
                  builder: (p) => Column(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Text(
                        switch (Localizations.localeOf(context).languageCode) {
                          'ar' => 'التقدم التعليمي الحالي',
                          'en' => 'Current learning progress',
                          _ => 'Progression pédagogique actuelle',
                        },
                        style: Theme.of(context).textTheme.titleMedium,
                      ),
                      Text('${p['evaluatedStudents']} · ${p['meanMasteryPercent'] == null ? '—' : '${(p['meanMasteryPercent'] as num).toStringAsFixed(1)}%'}'),
                      Text('${switch (Localizations.localeOf(context).languageCode) {
                        'ar' => 'نسبة النجاح في الامتحانات التجريبية',
                        'en' => 'Mock exam pass rate',
                        _ => 'Réussite aux examens blancs',
                      }} · ${p['mockPassPercent'] == null ? '—' : '${(p['mockPassPercent'] as num).toStringAsFixed(1)}%'}'),
                      for (final c in (p['weakCompetencies'] as List? ?? []))
                        ListTile(title: Text(c['label'].toString()), trailing: Text(c['students'].toString())),
                    ],
                  ),
                ),
                for (final d in days)
                  ListTile(
                    title: Text(d['date'].toString()),
                    subtitle: LinearProgressIndicator(
                      value: (d['lessons'] as int) / max,
                    ),
                    trailing: Text(d['lessons'].toString()),
                  ),
                for (final key in ['vehicles', 'instructors'])
                  for (final r in (a[key] as List? ?? []))
                    ListTile(
                      title: Text(r['id'].toString()),
                      subtitle: Text(
                        '$key · ${r['plannedMinutes']} min',
                      ),
                      trailing: Text(
                        r['utilizationPercent'] == null
                            ? '—'
                            : '${(r['utilizationPercent'] as num).toStringAsFixed(
                                    1,
                                  )}%',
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

/// Présente les débuts de leçon par jour et heure dans le fuseau de l'école.
class DashboardHeatmap extends StatelessWidget {
  const DashboardHeatmap({super.key, required this.slots});
  final List<dynamic> slots;

  @override
  Widget build(BuildContext context) {
    final counts = <(int, int), int>{};
    for (final slot in slots.whereType<Map>()) {
      final day = slot['dayOfWeek'];
      final hour = slot['hour'];
      final count = slot['lessons'];
      if (day is int && hour is int && count is int) counts[(day, hour)] = count;
    }
    final max = counts.values.fold<int>(1, (a, b) => a > b ? a : b);
    final weekdays = MaterialLocalizations.of(context).narrowWeekdays;
    final title = switch (Localizations.localeOf(context).languageCode) {
      'ar' => 'توزيع الحصص حسب الساعة',
      'en' => 'Lesson starts by hour',
      _ => 'Débuts de leçon par heure',
    };
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(title, style: Theme.of(context).textTheme.titleMedium),
        SingleChildScrollView(
          scrollDirection: Axis.horizontal,
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              for (int day = 1; day <= 7; day++)
                Row(children: [
                  SizedBox(width: 42, child: Text(weekdays[day % 7])),
                  for (int hour = 0; hour < 24; hour++)
                    Tooltip(
                      message: '${weekdays[day % 7]} $hour h · ${counts[(day, hour)] ?? 0}',
                      child: Container(
                        width: 32,
                        height: 32,
                        margin: const EdgeInsets.all(1),
                        alignment: Alignment.center,
                        color: Theme.of(context).colorScheme.primary.withValues(
                          alpha: 0.08 + 0.72 * (counts[(day, hour)] ?? 0) / max,
                        ),
                        child: Text('$hour', style: Theme.of(context).textTheme.labelSmall),
                      ),
                    ),
                ]),
            ],
          ),
        ),
      ],
    );
  }
}
