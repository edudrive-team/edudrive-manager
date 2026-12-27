import 'dart:convert';
import 'dart:ui' as ui;

import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../data/pdf_opener.dart';

class SignaturePage extends StatefulWidget {
  const SignaturePage({
    super.key,
    required this.lessonId,
    required this.studentId,
  });

  final String lessonId;
  final String studentId;

  @override
  State<SignaturePage> createState() => _SignaturePageState();
}

class _SignaturePageState extends State<SignaturePage> {
  final points = <Offset?>[];
  Object? error;
  String? message;
  bool busy = false;

  Future<void> run(bool sign) async {
    final api = M2Scope.of(context).api;

    setState(() {
      busy = true;
      error = null;
      message = null;
    });

    try {
      final list = await api.request(
        'GET',
        '/api/v1/pedagogy/students/${widget.studentId}/assessments',
      ) as List<dynamic>;

      final found = list.where(
        (a) => a['lessonId'] == widget.lessonId,
      );

      if (found.isEmpty) {
        message = 'Évalue d’abord la séance.';
      } else if (sign) {
        await api.request(
          'PUT',
          '/api/v1/pedagogy/assessments/${found.first['id']}/signature',
          body: {'pngBase64': base64Encode(await png())},
        );

        message = 'Signature enregistrée';
      } else {
        await openPdf(
          api,
          '/api/v1/pedagogy/assessments/${found.first['id']}/report.pdf',
          'seance.pdf',
        );
      }
    } catch (e) {
      error = e;
    }

    if (mounted) {
      setState(() => busy = false);
    }
  }

  Future<List<int>> png() async {
    final recorder = ui.PictureRecorder();
    final canvas = Canvas(recorder);

    canvas.drawColor(Colors.white, BlendMode.src);

    SignaturePainter(points).paint(
      canvas,
      const Size(320, 200),
    );

    final image = await recorder.endRecording().toImage(320, 200);
    final data = await image.toByteData(
      format: ui.ImageByteFormat.png,
    );

    return data!.buffer.asUint8List();
  }

  @override
  Widget build(BuildContext context) => Scaffold(
    appBar: AppBar(title: const Text('Signature de l’élève')),
    body: Column(
      children: [
        const SizedBox(height: 16),
        GestureDetector(
          onPanUpdate: (d) => setState(
            () => points.add(d.localPosition),
          ),
          onPanEnd: (_) => points.add(null),
          child: Container(
            width: 320,
            height: 200,
            color: Colors.white,
            child: ClipRect(
              child: CustomPaint(
                painter: SignaturePainter(points),
              ),
            ),
          ),
        ),
        TextButton(
          onPressed: () => setState(points.clear),
          child: const Text('Effacer'),
        ),
        FilledButton(
          onPressed: busy || points.isEmpty ? null : () => run(true),
          child: const Text('Valider la signature'),
        ),
        OutlinedButton(
          onPressed: busy ? null : () => run(false),
          child: const Text('Compte rendu PDF'),
        ),
        if (busy) const CircularProgressIndicator(),
        if (message != null) Text(message!),
        if (error != null) ErrorPanel(error: error!),
      ],
    ),
  );
}

class SignaturePainter extends CustomPainter {
  SignaturePainter(this.points);

  final List<Offset?> points;

  @override
  void paint(Canvas canvas, Size size) {
    final pen = Paint()
      ..color = Colors.black
      ..strokeWidth = 3;

    for (var i = 1; i < points.length; i++) {
      final a = points[i - 1];
      final b = points[i];

      if (a != null && b != null) {
        canvas.drawLine(a, b, pen);
      }
    }
  }

  @override
  bool shouldRepaint(SignaturePainter old) => true;
}