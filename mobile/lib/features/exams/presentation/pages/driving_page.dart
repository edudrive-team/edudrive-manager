import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class DrivingPage extends StatefulWidget {
  const DrivingPage({super.key, required this.studentId, this.canAdd = false});
  final String studentId;
  final bool canAdd;
  @override
  State<DrivingPage> createState() => _DrivingPageState();
}

class _DrivingPageState extends State<DrivingPage> {
  final notes = TextEditingController();
  bool passed = false;
  bool fault = false;
  bool busy = false;
  int revision = 0;
  Object? error;

  Future<void> save() async {
    final api = M2Scope.of(context).api;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      await api.request(
        'POST',
        '/api/v1/exams/driving/mock',
        body: {
          'studentId': widget.studentId,
          'takenOn': DateTime.now().toIso8601String().substring(0, 10),
          'passed': passed,
          'eliminatoryFault': fault,
          'observations': notes.text.trim(),
        },
      );
      notes.clear();
      revision++;
    } catch (e) {
      error = e;
    }
    if (mounted) setState(() => busy = false);
  }

  @override
  void dispose() {
    notes.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;
    return Scaffold(
      appBar: AppBar(title: const Text('Examens de conduite')),
      body: Column(
        children: [
          if (widget.canAdd) ...[
            SwitchListTile(
              title: const Text('Réussi'),
              value: passed,
              onChanged: (v) => setState(() => passed = v),
            ),
            SwitchListTile(
              title: const Text('Faute éliminatoire'),
              value: fault,
              onChanged: (v) => setState(() => fault = v),
            ),
            TextField(
              controller: notes,
              decoration: const InputDecoration(labelText: 'Observations'),
            ),
            FilledButton(
              onPressed: busy ? null : save,
              child: const Text('Ajouter'),
            ),
            if (error != null) ErrorPanel(error: error!),
          ],
          Expanded(
            child: AsyncPanel<List<dynamic>>(
              identity: widget.studentId,
              revision: revision,
              load: () async =>
                  await api.request(
                        'GET',
                        '/api/v1/exams/students/${widget.studentId}/driving',
                      )
                      as List<dynamic>,
              builder: (items) => ListView(
                children: [
                  for (final e in items)
                    ListTile(
                      title: Text('${e['takenOn']} - ${e['kind']}'),
                      subtitle: Text('${e['observations'] ?? ''}'),
                      trailing: Text(
                        e['passed'] == true ? 'Réussi' : 'Échoué',
                      ),
                    ),
                ],
              ),
            ),
          ),
        ],
      ),
    );
  }
}