import 'package:material_ui/material_ui.dart';

import 'signature_page.dart';
import '../widgets/trip_tracker.dart';
import 'replay_page.dart';
import 'package:qr_flutter/qr_flutter.dart';
import 'scan_page.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../exams/presentation/pages/driving_page.dart';
import 'assessment_page.dart';
import 'notes_page.dart';

class SessionPage extends StatefulWidget {
  const SessionPage({
    super.key,
    required this.lessonId,
    required this.studentId,
  });
  final String lessonId;
  final String studentId;
  @override
  State<SessionPage> createState() => _SessionPageState();
}

class _SessionPageState extends State<SessionPage> {
  final code = TextEditingController();
  String? token;
  bool gps = false;
  bool busy = false;
  String? message;
  Object? error;

  String get base => '/api/v1/pedagogy/lessons/${widget.lessonId}';

  Future<void> run(Future<void> Function() action) async {
    setState(() {
      busy = true;
      error = null;
      message = null;
    });
    try {
      await action();
      message = 'Enregistré';
    } catch (e) {
      error = e;
    }
    if (mounted) setState(() => busy = false);
  }

  Future<void> command(String name) => run(() async {
    await M2Scope.of(context).api.request(
      'POST',
      '$base/$name',
      body: {
        'studentId': widget.studentId,
        if (name == 'start') 'qrToken': code.text.trim(),
      },
    );
  });

  Future<void> showCode() => run(() async {
    final data =
        await M2Scope.of(context).api.request('POST', '$base/qr')
            as Map<String, dynamic>;
    token = data['token'] as String;
  });

  Future<void> consent(bool value) => run(() async {
    await M2Scope.of(context).api.request(
      'PUT',
      '$base/gps-consent',
      body: {'granted': value},
    );
    gps = value;
  });

  void open(Widget page) => Navigator.push(
    context,
    MaterialPageRoute<void>(builder: (_) => page),
  );

  @override
  void dispose() {
    code.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final student = M2Scope.of(context).session.studentId != null;
    return Scaffold(
      appBar: AppBar(title: const Text('Séance')),
      body: ListView(
        padding: const EdgeInsets.all(16),
        children: [
          if (busy) const LinearProgressIndicator(),
          if (error != null) ErrorPanel(error: error!),
          if (message != null) Text(message!),
                        ListTile(
                title: const Text('Voir le trajet'),
                onTap: () => open(
                  ReplayPage(
                    lessonId: widget.lessonId,
                    studentId: widget.studentId,
                  ),
                ),
              ),
          if (student) ...[
            FilledButton(
              onPressed: busy ? null : showCode,
              child: const Text('Afficher mon code de présence'),
            ),
            if (token != null)
  Center(
    child: QrImageView(
      data: token!,
      size: 220,
      backgroundColor: Colors.white,
    ),
  ),
            SwitchListTile(
              title: const Text('J’autorise le suivi GPS de cette leçon'),
              value: gps,
              onChanged: busy ? null : consent,
            ),
          ] else ...[
                          TripTracker(
                lessonId: widget.lessonId,
                studentId: widget.studentId,
              ),
                    OutlinedButton.icon(
          icon: const Icon(Icons.qr_code_scanner),
          label: const Text('Scanner'),
          onPressed: () async {
            final value = await Navigator.push<String>(
              context,
              MaterialPageRoute<String>(
                builder: (_) => const ScanPage(),
              ),
            );

            if (value != null && mounted) {
              code.text = value;
            }
          },
        ),
            TextField(
              controller: code,
              decoration: const InputDecoration(labelText: 'Code de l’élève'),
            ),
            FilledButton(
              onPressed: busy ? null : () => command('start'),
              child: const Text('Démarrer'),
            ),
            FilledButton.tonal(
              onPressed: busy ? null : () => command('stop'),
              child: const Text('Terminer'),
            ),
            OutlinedButton(
              onPressed: busy ? null : () => command('absent'),
              child: const Text('Élève absent'),
            ),
            ListTile(
              title: const Text('Évaluer la séance'),
              onTap: () => open(
                AssessmentPage(
                  lessonId: widget.lessonId,
                  studentId: widget.studentId,
                ),
              ),
            ),
                          ListTile(
                title: const Text('Signature et compte rendu'),
                onTap: () => open(
                  SignaturePage(
                    lessonId: widget.lessonId,
                    studentId: widget.studentId,
                  ),
                ),
              ),
            ListTile(
              title: const Text('Notes privées'),
              onTap: () => open(NotesPage(studentId: widget.studentId)),
            ),
            ListTile(
              title: const Text('Examen blanc de conduite'),
              onTap: () => open(
                DrivingPage(studentId: widget.studentId, canAdd: true),
              ),
            ),
          ],
        ],
      ),
    );
  }
}