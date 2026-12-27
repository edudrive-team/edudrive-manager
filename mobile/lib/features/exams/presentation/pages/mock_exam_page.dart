import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class MockExamPage extends StatefulWidget {
  const MockExamPage({super.key});
  @override
  State<MockExamPage> createState() => _MockExamPageState();
}

class _MockExamPageState extends State<MockExamPage> {
  Map<String, dynamic>? exam;
  Map<String, dynamic>? result;
  final answers = <int, int>{};
  Object? error;
  bool busy = false;
  Timer? timer;
  int seconds = 0;

  String mode = 'NORMAL';

  Future<void> call(Future<void> Function() action) async {
    if (busy) return;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      await action();
    } catch (e) {
      error = e;
    }
    if (mounted) setState(() => busy = false);
  }

  Future<void> start() => call(() async {
    final api = M2Scope.of(context).api;
        final data =
        await api.request('POST', '/api/v1/exams/mock', query: {'mode': mode})
            as Map<String, dynamic>;
    if (!mounted) return;
    exam = data;
    final end = DateTime.parse(data['expiresAt'] as String);
    seconds = end.difference(api.serverNow).inSeconds;
    timer = Timer.periodic(const Duration(seconds: 1), (t) {
      setState(() => seconds = end.difference(api.serverNow).inSeconds);
      if (seconds <= 0) {
        t.cancel();
        submit();
      }
    });
  });

  Future<void> submit() => call(() async {
    final data = await M2Scope.of(context).api.request(
      'POST',
      '/api/v1/exams/mock/${exam!['examId']}/submit',
      body: {
        'answers': {for (final a in answers.entries) '${a.key}': a.value},
      },
    ) as Map<String, dynamic>;
    timer?.cancel();
    result = data;
  });

  @override
  void dispose() {
    timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final questions = exam?['questions'] as List<dynamic>? ?? [];
    final corrections = {
      for (final c in result?['corrections'] as List<dynamic>? ?? [])
        c['questionId'] as int: c,
    };
    final left = seconds < 0 ? 0 : seconds;
    return Scaffold(
      appBar: AppBar(
        title: Text(
          exam == null || result != null
              ? 'Examen blanc'
              : 'Temps : ${left ~/ 60}:${'${left % 60}'.padLeft(2, '0')}',
        ),
      ),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          if (error != null) ErrorPanel(error: error!),
          if (busy) const LinearProgressIndicator(),
                    if (exam == null)
            DropdownButton<String>(
              value: mode,
              items: const [
                DropdownMenuItem(value: 'NORMAL', child: Text('Examen blanc')),
                DropdownMenuItem(
                  value: 'WEAK_THEMES',
                  child: Text('Mes thèmes faibles'),
                ),
                DropdownMenuItem(
                  value: 'MISSED',
                  child: Text('Mes questions ratées'),
                ),
              ],
              onChanged: (v) => setState(() => mode = v!),
            ),
          if (exam == null)
            FilledButton(
              onPressed: busy ? null : start,
              child: const Text('Commencer'),
            ),
          if (result != null)
            Text(
              'Score : ${result!['scorePercent']} % - '
              '${result!['passed'] == true ? 'Réussi' : 'Échoué'}',
              style: Theme.of(context).textTheme.headlineSmall,
            ),
          for (final q in questions)
            Card(
              child: Padding(
                padding: const EdgeInsets.all(12),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Text(q['statement'] as String),
                    for (final (i, choice)
                        in (q['choices'] as List<dynamic>).indexed)
                      ListTile(
                        leading: Icon(
                          answers[q['id']] == i
                              ? Icons.radio_button_checked
                              : Icons.radio_button_off,
                        ),
                        title: Text(choice as String),
                        trailing: corrections[q['id']]?['correct'] == i
                            ? const Icon(Icons.check, color: Colors.green)
                            : null,
                        onTap: result != null
                            ? null
                            : () => setState(
                                () => answers[q['id'] as int] = i,
                              ),
                      ),
                    if (result != null)
                      Text('${corrections[q['id']]?['explanation'] ?? ''}'),
                  ],
                ),
              ),
            ),
          if (exam != null && result == null)
            FilledButton(
              onPressed: busy ? null : submit,
              child: const Text('Terminer'),
            ),
        ],
      ),
    );
  }
} 