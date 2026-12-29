import 'package:material_ui/material_ui.dart';

import 'charts_page.dart';
import '../../data/pdf_opener.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../data/datasources/pedagogy_remote.dart';

class LearningBookPage extends StatelessWidget {
  const LearningBookPage({super.key, required this.studentId});
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;
    return Scaffold(
      appBar: AppBar(title: const Text('Mon livret')),
      body: AsyncPanel<LearningBook>(
        identity: studentId,
        load: () => PedagogyRemote(api).book(studentId),
        builder: (book) => ListView(
          padding: const EdgeInsets.all(16),
          children: [
                            FilledButton.tonal(
            onPressed: () => Navigator.push(
              context,
              MaterialPageRoute<void>(
                builder: (_) => ChartsPage(studentId: studentId),
              ),
            ),
            child: const Text('Voir mes graphiques'),
          ),
                              OutlinedButton.icon(
          icon: const Icon(Icons.picture_as_pdf),
          label: const Text('Télécharger le livret'),
          onPressed: () async {
            try {
              await openPdf(
                api,
                '/api/v1/pedagogy/students/$studentId/book.pdf',
                'livret.pdf',
              );
            } catch (e) {
              if (context.mounted) {
                ScaffoldMessenger.of(context).showSnackBar(
                  const SnackBar(
                    content: Text('Téléchargement impossible'),
                  ),
                );
              }
            }
          },
        ),
            Text('Maîtrise globale : ${(book.mastery * 100).round()} %'),
            const SizedBox(height: 8),
            LinearProgressIndicator(value: book.mastery),
            const SizedBox(height: 24),
            Text('À renforcer', style: Theme.of(context).textTheme.titleLarge),
            if (book.weak.isEmpty) const Text('Aucun point faible signalé.'),
            for (final item in book.weak) Text('• $item'),
            const SizedBox(height: 24),
            Text('Historique', style: Theme.of(context).textTheme.titleLarge),
            if (book.history.isEmpty) const Text('Aucune séance évaluée.'),
            for (final a in book.history)
              Card(
                child: ExpansionTile(
                  title: Text(
                    'Séance du ${(a['createdAt'] as String).substring(0, 10)}',
                  ),
                  subtitle: Text(a['comment'] as String? ?? ''),
                  children: [
                    for (final i in a['items'] as List<dynamic>)
                      ListTile(
                        title: Text(book.labels[i['competencyId']] ?? '?'),
                        subtitle: Text(i['comment'] as String? ?? ''),
                        trailing: Text('${i['level']}'),
                      ),
                  ],
                ),
              ),
          ],
        ),
      ),
    );
  }
}