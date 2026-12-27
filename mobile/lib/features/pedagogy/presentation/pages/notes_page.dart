import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class NotesPage extends StatefulWidget {
  const NotesPage({super.key, required this.studentId});
  final String studentId;
  @override
  State<NotesPage> createState() => _NotesPageState();
}

class _NotesPageState extends State<NotesPage> {
  final content = TextEditingController();
  bool busy = false;
  int revision = 0;
  Object? error;

  String get path => '/api/v1/pedagogy/students/${widget.studentId}/notes';

  Future<void> save() async {
    if (content.text.trim().isEmpty) return;
    final api = M2Scope.of(context).api;
    setState(() {
      busy = true;
      error = null;
    });
    try {
      await api.request('POST', path, body: {'content': content.text.trim()});
      content.clear();
      revision++;
    } catch (e) {
      error = e;
    }
    if (mounted) setState(() => busy = false);
  }

  @override
  void dispose() {
    content.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;
    return Scaffold(
      appBar: AppBar(title: const Text('Notes privées')),
      body: Column(
        children: [
          TextField(
            controller: content,
            maxLength: 2000,
            decoration: const InputDecoration(labelText: 'Nouvelle note'),
          ),
          FilledButton(
            onPressed: busy ? null : save,
            child: const Text('Ajouter'),
          ),
          if (error != null) ErrorPanel(error: error!),
          Expanded(
            child: AsyncPanel<List<dynamic>>(
              revision: revision,
              load: () async =>
                  await api.request('GET', path) as List<dynamic>,
              builder: (items) => ListView(
                children: [
                  for (final n in items)
                    ListTile(
                      title: Text('${n['content']}'),
                      subtitle: Text('${n['createdAt']}'.substring(0, 10)),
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