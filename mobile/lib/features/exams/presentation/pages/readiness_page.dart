import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class ReadinessPage extends StatelessWidget {
  const ReadinessPage({super.key, required this.studentId});
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;
    final base = '/api/v1/exams/students/$studentId';
    return Scaffold(
      appBar: AppBar(title: const Text('Ma préparation')),
      body: AsyncPanel<List<dynamic>>(
        identity: studentId,
        load: () => Future.wait<dynamic>([
          api.request('GET', '$base/readiness'),
          api.request('GET', '$base/mock'),
        ]),
        builder: (data) {
          final ready = data[0] as Map<String, dynamic>;
          final history = data[1] as List<dynamic>;
          final score = ready['score'] as int;
          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              Text(
                'Score : $score %',
                style: Theme.of(context).textTheme.headlineMedium,
              ),
              LinearProgressIndicator(value: score / 100),
              const SizedBox(height: 8),
              Text(
                ready['eligible'] == true
                    ? 'Prêt pour l’examen'
                    : 'Pas encore prêt',
              ),
              Text('Date conseillée : ${ready['advisedDate']}'),
              for (final item in ready['toStrengthen'] as List<dynamic>)
                Text('• $item'),
              const SizedBox(height: 24),
              Text(
                'Examens passés',
                style: Theme.of(context).textTheme.titleLarge,
              ),
              if (history.isEmpty) const Text('Aucun examen.'),
              for (final e in history)
                ListTile(
                  title: Text((e['startedAt'] as String).substring(0, 10)),
                  trailing: Text(
                    e['scorePercent'] == null
                        ? 'Non remis'
                        : '${e['scorePercent']} %',
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}