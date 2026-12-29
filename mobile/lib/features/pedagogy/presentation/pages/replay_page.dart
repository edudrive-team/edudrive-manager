
import 'package:flutter_map/flutter_map.dart';
import 'package:latlong2/latlong.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class ReplayPage extends StatelessWidget {
  const ReplayPage({
    super.key,
    required this.lessonId,
    required this.studentId,
  });

  final String lessonId;
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final api = M2Scope.of(context).api;

    return Scaffold(
      appBar: AppBar(title: const Text('Trajet')),
      body: AsyncPanel<Map<String, dynamic>>(
        load: () async =>
            await api.request(
              'GET',
              '/api/v1/pedagogy/lessons/$lessonId/replay',
              query: {'studentId': studentId},
            ) as Map<String, dynamic>,
        builder: (data) {
          final points = [
            for (final p in data['points'] as List<dynamic>)
              LatLng(
                (p['latitude'] as num).toDouble(),
                (p['longitude'] as num).toDouble(),
              ),
          ];

          if (points.isEmpty) {
            return const Center(
              child: Text('Aucun trajet enregistré.'),
            );
          }

          return FlutterMap(
            options: MapOptions(
              initialCenter: points.first,
              initialZoom: 15,
            ),
            children: [
              TileLayer(
                urlTemplate:
                    'https://tile.openstreetmap.org/{z}/{x}/{y}.png',
                userAgentPackageName: 'ma.ensmr.edudrive',
              ),
              PolylineLayer(
                polylines: [
                  Polyline(
                    points: points,
                    strokeWidth: 4,
                    color: Colors.blue,
                  ),
                ],
              ),
              Align(
                alignment: Alignment.topCenter,
                child: Chip(
                  label: Text('${data['distanceKm']} km'),
                ),
              ),
              const Align(
                alignment: Alignment.bottomRight,
                child: Text('© OpenStreetMap contributors'),
              ),
            ],
          );
        },
      ),
    );
  }
}
