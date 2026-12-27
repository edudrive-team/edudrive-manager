import 'package:material_ui/material_ui.dart';

import '../../data/offline_queue.dart';
import '../../../../core/errors/api_failure.dart';
import '../widgets/comment_tools.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class AssessmentPage extends StatefulWidget {
  const AssessmentPage({
    super.key,
    required this.lessonId,
    required this.studentId,
  });
  final String lessonId;
  final String studentId;
  @override
  State<AssessmentPage> createState() => _AssessmentPageState();
}

class _AssessmentPageState extends State<AssessmentPage> {
  static const names = [
    'Non abordée',
    'À acquérir',
    'En cours',
    'Acquise',
    'Maîtrisée',
  ];
  final levels = <int, int>{};
  final comment = TextEditingController();
  Object? error;
  bool busy = false;

 
Future<void> save() async {
  final api = M2Scope.of(context).api;
  final actorId = M2Scope.of(context).session.actorId;

  setState(() {
    busy = true;
    error = null;
  });

  final body = <String, dynamic>{
    'lessonId': widget.lessonId,
    'studentId': widget.studentId,
    'comment': comment.text.trim(),
    'items': [
      for (final e in levels.entries)
        {'competencyId': e.key, 'level': e.value},
    ],
  };

  try {
    await api.request(
      'POST',
      '/api/v1/pedagogy/assessments',
      body: body,
    );

    if (mounted) Navigator.pop(context);
  } catch (e) {
    if (e is ApiFailure && e.uncertain) {
      await OfflineQueue(actorId).add(body);

      if (mounted) Navigator.pop(context);
    } else if (mounted) {
      setState(() {
        error = e;
        busy = false;
      });
    }
  }
}
  @override
  void dispose() {
    comment.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;
    return Scaffold(
      appBar: AppBar(title: const Text('Évaluer la séance')),
      body: AsyncPanel<List<dynamic>>(
        load: () async =>
            await api.request('GET', '/api/v1/pedagogy/competencies')
                as List<dynamic>,
        builder: (competencies) => ListView(
          padding: const EdgeInsets.all(16),
          children: [
            for (final c in competencies)
              ListTile(
                title: Text(c['label'] as String),
                subtitle: DropdownButton<int>(
                  isExpanded: true,
                  value: levels[c['id']],
                  hint: const Text('Non travaillée'),
                  items: [
                    for (var i = 0; i < names.length; i++)
                      DropdownMenuItem(value: i, child: Text(names[i])),
                  ],
                  onChanged: (v) =>
                      setState(() => levels[c['id'] as int] = v!),
                ),
              ),
            TextField(
              controller: comment,
              maxLength: 2000,
              maxLines: 3,
              decoration: const InputDecoration(labelText: 'Observations'),
            ),
            CommentTools(controller: comment),
            if (error != null) ErrorPanel(error: error!),
            FilledButton(
              onPressed: busy || levels.isEmpty ? null : save,
              child: const Text('Enregistrer'),
            ),
          ],
        ),
      ),
    );
  }
}