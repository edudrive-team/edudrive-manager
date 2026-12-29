import 'dart:math';

import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class ChartsPage extends StatelessWidget {
  const ChartsPage({super.key, required this.studentId});

  final String studentId;

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;

    return Scaffold(
      appBar: AppBar(title: const Text('Ma progression')),
      body: AsyncPanel<Map<String, dynamic>>(
        load: () async =>
            await api.request(
                  'GET',
                  '/api/v1/pedagogy/students/$studentId/progress',
                )
                as Map<String, dynamic>,
        builder: (data) {
          final domains = data['domainAverages'] as Map<String, dynamic>;

          final curve = [
            for (final p in data['timeline'] as List<dynamic>)
              (p['average'] as num).toDouble(),
          ];

          return ListView(
            padding: const EdgeInsets.all(16),
            children: [
              const Text('Par domaine (sur 4)'),
              SizedBox(
                height: 260,
                child: CustomPaint(
                  painter: RadarPainter([
                    for (final v in domains.values) (v as num).toDouble(),
                  ]),
                ),
              ),
              for (final (i, e) in domains.entries.indexed)
                Text(
                  '${i + 1}. ${e.key} : ${(e.value as num).toStringAsFixed(1)}',
                ),
              const SizedBox(height: 24),
              const Text('Évolution'),
              SizedBox(
                height: 160,
                child: CustomPaint(
                  painter: CurvePainter(curve),
                ),
              ),
            ],
          );
        },
      ),
    );
  }
}

class RadarPainter extends CustomPainter {
  RadarPainter(this.values);

  final List<double> values;

  @override
  void paint(Canvas canvas, Size size) {
    if (values.isEmpty) return;

    final center = size.center(Offset.zero);
    final radius = size.shortestSide / 2 - 16;

    final line = Paint()
      ..color = Colors.teal
      ..style = PaintingStyle.stroke
      ..strokeWidth = 2;

    canvas.drawCircle(center, radius, line);

    final shape = <Offset>[];

    for (var i = 0; i < values.length; i++) {
      final angle = -pi / 2 + 2 * pi * i / values.length;
      final axis = Offset(cos(angle), sin(angle));

      canvas.drawLine(center, center + axis * radius, line);

      shape.add(center + axis * radius * (values[i] / 4));
    }

    canvas.drawPath(
      Path()..addPolygon(shape, true),
      line..strokeWidth = 4,
    );
  }

  @override
  bool shouldRepaint(RadarPainter old) => true;
}

class CurvePainter extends CustomPainter {
  CurvePainter(this.values);

  final List<double> values;

  @override
  void paint(Canvas canvas, Size size) {
    if (values.isEmpty) return;

    final pen = Paint()
      ..color = Colors.teal
      ..strokeWidth = 3;

    Offset at(int i) => Offset(
      values.length == 1
          ? size.width / 2
          : size.width * i / (values.length - 1),
      size.height * (1 - values[i] / 4),
    );

    for (var i = 0; i < values.length; i++) {
      canvas.drawCircle(at(i), 4, pen);

      if (i > 0) {
        canvas.drawLine(at(i - 1), at(i), pen);
      }
    }
  }

  @override
  bool shouldRepaint(CurvePainter old) => true;
}