
import 'dart:async';

import 'package:geolocator/geolocator.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/widgets/async_panel.dart';

class TripTracker extends StatefulWidget {
  const TripTracker({
    super.key,
    required this.lessonId,
    required this.studentId,
  });

  final String lessonId;
  final String studentId;

  @override
  State<TripTracker> createState() => _TripTrackerState();
}

class _TripTrackerState extends State<TripTracker> {
  StreamSubscription<Position>? subscription;
  final pending = <Map<String, dynamic>>[];
  bool sending = false;
  Object? error;

  Future<void> start() async {
    var permission = await Geolocator.checkPermission();

    if (permission == LocationPermission.denied) {
      permission = await Geolocator.requestPermission();
    }

    if (!mounted ||
        permission == LocationPermission.denied ||
        permission == LocationPermission.deniedForever) {
      return;
    }

    subscription = Geolocator.getPositionStream(
      locationSettings: const LocationSettings(
        accuracy: LocationAccuracy.high,
        distanceFilter: 10,
      ),
    ).listen((p) {
      pending.add({
        'latitude': p.latitude,
        'longitude': p.longitude,
        'recordedAt': p.timestamp.toUtc().toIso8601String(),
      });

      if (pending.length >= 10) send();

      if (mounted) setState(() {});
    });

    setState(() {});
  }

  Future<void> send() async {
    if (sending || pending.isEmpty || !mounted) return;

    sending = true;
    final batch = List.of(pending);

    try {
      await M2Scope.of(context).api.request(
        'POST',
        '/api/v1/pedagogy/lessons/${widget.lessonId}/track',
        body: {
          'studentId': widget.studentId,
          'points': batch,
        },
      );

      pending.removeRange(0, batch.length);
      error = null;
    } catch (e) {
      error = e;
    }

    sending = false;

    if (mounted) setState(() {});
  }

  Future<void> stop() async {
    await subscription?.cancel();
    subscription = null;
    await send();

    if (mounted) setState(() {});
  }

  @override
  void dispose() {
    subscription?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      FilledButton.tonal(
        onPressed: subscription == null ? start : stop,
        child: Text(
          subscription == null
              ? 'Suivre le trajet'
              : 'Arrêter le suivi',
        ),
      ),
      if (pending.isNotEmpty)
        Text('Points à envoyer : ${pending.length}'),
      if (error != null)
        ErrorPanel(error: error!, retry: send),
    ],
  );
}
