import 'package:material_ui/material_ui.dart';

import 'signature_page.dart';
import '../widgets/trip_tracker.dart';
import 'replay_page.dart';

import 'package:qr_flutter/qr_flutter.dart';

import 'scan_page.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../booking/domain/entities/booking_models.dart';
import '../../../booking/presentation/widgets/lesson_card.dart';
import '../../../../core/network/m4_api.dart';
import '../../../communication/data/repositories/http_communication_repository.dart';
import '../../../communication/presentation/pages/communication_page.dart';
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
  bool saved = false;
  int revision = 0;
  Object? error;

  String get base => '/api/v1/pedagogy/lessons/${widget.lessonId}';

  Future<void> run(Future<void> Function() action) async {
    setState(() {
      busy = true;
      error = null;
      saved = false;
    });
    try {
      await action();
      saved = true;
      revision++;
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
    final data = await M2Scope.of(
      context,
    ).api.request('POST', '$base/qr') as Map<String, dynamic>;
    token = data['token'] as String;
  });

  Future<void> consent(bool value) => run(() async {
    await M2Scope.of(context).api
        .request('PUT', '$base/gps-consent', body: {'granted': value});
    gps = value;
  });

  void open(Widget page) =>
      Navigator.push(context, MaterialPageRoute<void>(builder: (_) => page));

  @override
  void dispose() {
    code.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final student = d.session.studentId != null;
    return AppScaffold(
      title: Text(context.t('ux.sessionTitle')),
      body: ListView(
        padding: const EdgeInsets.all(20),
        children: [
          AsyncPanel<Lesson>(
            revision: revision + d.realtime.revision,
            load: () => d.booking.lesson(widget.lessonId),
            builder: (lesson) => AppCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.start,
                children: [
                  Text(
                    lesson.type.name,
                    style: Theme.of(context).textTheme.headlineSmall,
                  ),
                  const SizedBox(height: 8),
                  StatusChip(lessonStatusKey(lesson.status)),
                ],
              ),
            ),
          ),
          const SizedBox(height: 18),
          if (busy) const LinearProgressIndicator(),
          if (error != null) ErrorPanel(error: error!),
          if (saved)
            Padding(
              padding: const EdgeInsets.only(bottom: 12),
              child: Align(
                alignment: AlignmentDirectional.centerStart,
                child: AppStatusChip(
                  context.t('ux.saved'),
                  tone: StatusTone.good,
                ),
              ),
            ),
          SectionHeader(context.t('ux.presence')),
          AppCard(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                if (student) ...[
                  FilledButton.icon(
                    onPressed: busy ? null : showCode,
                    icon: const Icon(Icons.qr_code_2),
                    label: Text(context.t('ux.showQr')),
                  ),
                  if (token != null)
                    Center(
                      child: QrImageView(
                        data: token!,
                        size: 200,
                        backgroundColor: Colors.white,
                      ),
                    ),
                ] else ...[
                  TextField(
                    controller: code,
                    decoration: InputDecoration(
                      labelText: context.t('ux.studentCode'),
                    ),
                  ),
                  const SizedBox(height: 10),
                  OutlinedButton.icon(
                    icon: const Icon(Icons.qr_code_scanner),
                    label: Text(context.t('ux.scanQr')),
                    onPressed: busy
                        ? null
                        : () async {
                            final value = await Navigator.push<String>(
                              context,
                              MaterialPageRoute<String>(
                                builder: (_) => const ScanPage(),
                              ),
                            );
                            if (value != null && mounted) code.text = value;
                          },
                  ),
                  const SizedBox(height: 8),
                  FilledButton(
                    onPressed: busy ? null : () => command('start'),
                    child: Text(context.t('ux.sessionStart')),
                  ),
                ],
              ],
            ),
          ),
          const SizedBox(height: 20),
          SectionHeader(context.t(student ? 'ux.track' : 'ux.inSession')),
          AppCard(
            padding: student ? EdgeInsets.zero : const EdgeInsets.all(16),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                if (student)
                  SwitchListTile(
                    title: Text(context.t('ux.allowGps')),
                    value: gps,
                    onChanged: busy ? null : consent,
                  )
                else ...[
                  TripTracker(
                    lessonId: widget.lessonId,
                    studentId: widget.studentId,
                  ),
                  const SizedBox(height: 10),
                  FilledButton.tonal(
                    onPressed: busy ? null : () => command('stop'),
                    child: Text(context.t('ux.sessionStop')),
                  ),
                  const SizedBox(height: 8),
                  OutlinedButton(
                    onPressed: busy ? null : () => command('absent'),
                    child: Text(context.t('ux.sessionAbsent')),
                  ),
                ],
                ListTile(
                  leading: const Icon(Icons.map_outlined),
                  title: Text(context.t('ux.replay')),
                  onTap: () => open(
                    ReplayPage(
                      lessonId: widget.lessonId,
                      studentId: widget.studentId,
                    ),
                  ),
                ),
              ],
            ),
          ),
          const SizedBox(height: 20),
          SectionHeader(context.t('ux.afterSession')),
          AppCard(
            padding: EdgeInsets.zero,
            child: Column(
              children: [
                if (!student) ...[
                  _action(
                    context,
                    Icons.checklist_outlined,
                    'ux.evaluate',
                    () => open(
                      AssessmentPage(
                        lessonId: widget.lessonId,
                        studentId: widget.studentId,
                      ),
                    ),
                  ),
                  _action(
                    context,
                    Icons.draw_outlined,
                    'ux.signature',
                    () => open(
                      SignaturePage(
                        lessonId: widget.lessonId,
                        studentId: widget.studentId,
                      ),
                    ),
                  ),
                  _action(
                    context,
                    Icons.notes_outlined,
                    'ux.notes',
                    () => open(NotesPage(studentId: widget.studentId)),
                  ),
                  _action(
                    context,
                    Icons.assignment_outlined,
                    'ux.driving',
                    () => open(
                      DrivingPage(studentId: widget.studentId, canAdd: true),
                    ),
                  ),
                ],
                _action(
                  context,
                  Icons.chat_bubble_outline,
                  'ux.lessonContext',
                  () => open(
                    ConversationPage(
                      api: HttpCommunicationRepository(M4Api(d.api)),
                      type: 'LESSON',
                      id: widget.lessonId,
                    ),
                  ),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }

  Widget _action(
    BuildContext context,
    IconData icon,
    String label,
    VoidCallback open,
  ) => ListTile(
    leading: Icon(icon),
    title: Text(context.t(label)),
    trailing: const Icon(Icons.chevron_right),
    onTap: open,
  );
}
