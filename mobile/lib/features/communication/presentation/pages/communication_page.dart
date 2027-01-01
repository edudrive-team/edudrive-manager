import 'package:material_ui/material_ui.dart';
import 'package:geolocator/geolocator.dart';

import '../../domain/repositories/communication_repository.dart';
import '../widgets/m4_widgets.dart';

/// Présente les conversations, les retours, les alertes et la météo.
class CommunicationPage extends StatefulWidget {
  const CommunicationPage({super.key, required this.api});
  final CommunicationRepository api;
  @override
  State<CommunicationPage> createState() => _CommunicationPageState();
}

/// Gère les formulaires et actualise les alertes après une action.
class _CommunicationPageState extends State<CommunicationPage> {
  int revision = 0;
  /// Prépare les données du message, du retour ou de l'alerte.
  Future<void> command(String type, {double? latitude, double? longitude}) async {
    // Le formulaire dépend du message, du retour ou de l'alerte choisis.
    final fields = switch (type) {
      'message' => const [
        M4Field('contextType', options: ['LESSON', 'DOSSIER']),
        M4Field('contextId'),
        M4Field('recipientId'),
        M4Field('body'),
      ],
      'feedback' => const [
        M4Field('targetId'),
        M4Field('contextId', optional: true),
        M4Field('rating', number: true),
        M4Field('comment', optional: true),
      ],
      _ => [
        const M4Field('alertType', options: ['EMERGENCY', 'APPROACH', 'FLEET', 'REPORT']),
        const M4Field('details'),
        M4Field('latitude', number: true, optional: true, initial: latitude?.toString() ?? ''),
        M4Field('longitude', number: true, optional: true, initial: longitude?.toString() ?? ''),
        const M4Field('contextId', optional: true),
      ],
    };
    final ok = await m4Form(context, type, fields, (v, key) {
      if (type == 'message') {
        return widget.api.post(
          '/api/communication/conversations/${v['contextType']}/${v['contextId']}/messages',
          {
            'recipientId': v['recipientId'],
            'body': v['body'],
          },
          key: key,
        );
      }
      if (type == 'feedback') {
        return widget.api.post('/api/communication/feedback', {
          'targetId': v['targetId'],
          'lessonReference': v['contextId'],
          'rating': v['rating'],
          'comment': v['comment'],
        });
      }
      return widget.api.post('/api/communication/alerts', {
        'alertType': v['alertType'],
        'details': v['details'],
        'lessonReference': v['contextId'],
        'latitude': v['latitude'],
        'longitude': v['longitude'],
      });
    });
    if (ok && mounted) setState(() => revision++);
  }

  /// Lit une position ponctuelle à la demande et laisse l'utilisateur confirmer l'alerte.
  Future<void> emergencyWithLocation() async {
    try {
      if (!await Geolocator.isLocationServiceEnabled()) {
        throw StateError('Location service unavailable');
      }
      var permission = await Geolocator.checkPermission();
      if (permission == LocationPermission.denied) {
        permission = await Geolocator.requestPermission();
      }
      if (permission == LocationPermission.denied ||
          permission == LocationPermission.deniedForever) {
        throw StateError('Location permission unavailable');
      }
      final position = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(
          accuracy: LocationAccuracy.high,
          timeLimit: Duration(seconds: 15),
        ),
      );
      if (mounted) {
        await command('alert', latitude: position.latitude, longitude: position.longitude);
      }
    } catch (_) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(
          m4t(context, 'locationUnavailable'),
        )));
      }
    }
  }

  /// Charge une conversation ou la météo de la ville saisie.
  Future<void> lookup(String type) async {
    await m4Form(
      context,
      type,
      type == 'weather'
          ? const [M4Field('area')]
          : const [
              M4Field('contextType', options: ['LESSON', 'DOSSIER']),
              M4Field('contextId'),
            ],
      (v, _) async {
        final path = type == 'weather'
            ? '/api/communication/weather'
            : '/api/communication/conversations/${v['contextType']}/${v['contextId']}';
        final data = await widget.api.get(
          path,
          type == 'weather'
              ? {'area': v['area'].toString()}
              : null,
        );
        if (mounted) {
          await showDialog<void>(
            context: context,
            builder: (ctx) => AlertDialog(
              title: Text(m4t(ctx, type)),
              content: SingleChildScrollView(child: Text(data.toString())),
              actions: [
                TextButton(
                  onPressed: () => Navigator.pop(ctx),
                  child: Text(m4t(ctx, 'cancel')),
                ),
              ],
            ),
          );
        }
        return data;
      },
    );
  }

  /// Met à jour l'état d'une alerte et recharge la liste.
  Future<void> update(String id, String state) async {
    try {
      await widget.api.post(
        '/api/communication/alerts/$id/$state',
        {},
      );
      if (mounted) setState(() => revision++);
    } catch (e) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(e.toString())));
      }
    }
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Wrap(
        children: [
          for (final a in ['message', 'feedback', 'alert'])
            TextButton(
              onPressed: () => command(a),
              child: Text(m4t(context, a)),
            ),
          TextButton(
            onPressed: () => lookup('history'),
            child: Text(m4t(context, 'history')),
          ),
          TextButton(
            onPressed: () => lookup('weather'),
            child: Text(m4t(context, 'weather')),
          ),
          TextButton(
            onPressed: emergencyWithLocation,
            child: Text(m4t(context, 'emergencyLocation')),
          ),
        ],
      ),
      Expanded(
        child: M4List(
          load: () => widget.api.get('/api/communication/alerts'),
          revision: revision,
          row: (a) => Card(
            child: ListTile(
              title: Text(a['alertType'].toString()),
              subtitle: Text(
                '${a['details']} · ${a['status']}',
              ),
              trailing: a['status'] != 'RESOLVED'
                  ? IconButton(
                      tooltip: m4t(context, 'resolve'),
                      icon: const Icon(Icons.check),
                      onPressed: () => update(a['id'].toString(), 'resolve'),
                    )
                  : null,
            ),
          ),
        ),
      ),
    ],
  );
}
