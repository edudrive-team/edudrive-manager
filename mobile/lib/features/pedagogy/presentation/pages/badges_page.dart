import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class BadgesPage extends StatelessWidget {
  const BadgesPage({super.key, required this.studentId});
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;
    return Scaffold(
      appBar: AppBar(title: const Text('Mes badges')),
      body: AsyncPanel<Map<String, dynamic>>(
        identity: studentId,
        load: () async =>
            await api.request(
                  'GET',
                  '/api/v1/pedagogy/students/$studentId/badges',
                )
                as Map<String, dynamic>,
        builder: (data) => ListView(
          padding: const EdgeInsets.all(16),
          children: [
            Text(
              'Niveau ${data['level']}',
              style: Theme.of(context).textTheme.headlineMedium,
            ),
            if ((data['badges'] as List<dynamic>).isEmpty)
              const Text('Aucun badge pour le moment.'),
            for (final badge in data['badges'] as List<dynamic>)
              ListTile(
                leading: const Icon(Icons.emoji_events_outlined),
                title: Text('$badge'),
              ),
          ],
        ),
      ),
    );
  }
}