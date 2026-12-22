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
      final file = File(dir.path + '/edudrive-activite.' + format);
      await file.writeAsBytes(bytes, flush: true);
      if (mounted)
        await SharePlus.instance.share(ShareParams(files: [XFile(file.path)]));
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(e.toString())));
    }
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Wrap(
        children: [
          TextButton(
            onPressed: () => pick(true),
            child: Text(m4t(context, 'from') + ' ' + date(from)),
          ),
          TextButton(
            onPressed: () => pick(false),
            child: Text(m4t(context, 'to') + ' ' + date(to)),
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
                        label: Text(key + ' : ' + (a[key]?.toString() ?? '—')),
                      ),
                  ],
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
                        key + ' · ' + r['plannedMinutes'].toString() + ' min',
                      ),
                      trailing: Text(
                        r['utilizationPercent'] == null
                            ? '—'
                            : (r['utilizationPercent'] as num).toStringAsFixed(
                                    1,
                                  ) +
                                  '%',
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
