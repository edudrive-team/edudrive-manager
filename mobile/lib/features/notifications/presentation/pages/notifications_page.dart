import 'package:material_ui/material_ui.dart';

import '../../domain/repositories/notifications_repository.dart';
import '../../../communication/presentation/widgets/m4_widgets.dart';

/// Affiche les notifications et permet de modifier les préférences.
class NotificationsPage extends StatefulWidget {
  const NotificationsPage({super.key, required this.api, required this.actor});
  final NotificationsRepository api;
  final String actor;
  @override
  State<NotificationsPage> createState() => _NotificationsPageState();
}

/// Actualise le centre après lecture ou modification des préférences.
class _NotificationsPageState extends State<NotificationsPage> {
  int revision = 0;
  /// Modifie la préférence générale d'un canal.
  Future<void> preference() async {
    final ok = await m4Form(
      context,
      'preferences',
      const [
        M4Field('channel', options: ['PUSH', 'EMAIL']),
        M4Field('enabled', options: ['true', 'false']),
      ],
      (v, _) => widget.api.put(
        '/api/notifications/preferences',
        {'channel': v['channel'], 'enabled': v['enabled'] == 'true'},
        query: {'userId': widget.actor},
      ),
    );
    if (ok && mounted) setState(() => revision++);
  }

  /// Modifie la préférence d'un canal pour un type d'événement.
  /// Une préférence par type complète le choix général du canal.
  Future<void> typePreference() async {
    final ok = await m4Form(
      context,
      'typePreferences',
      const [
        M4Field('eventType'),
        M4Field('channel', options: ['PUSH', 'EMAIL']),
        M4Field('enabled', options: ['true', 'false']),
      ],
      (v, _) => widget.api.put(
        '/api/notifications/preferences/types',
        {
          'eventType': v['eventType'].toString().toUpperCase(),
          'channel': v['channel'],
          'enabled': v['enabled'] == 'true',
        },
        query: {'userId': widget.actor},
      ),
    );
    if (ok && mounted) setState(() => revision++);
  }

  /// Marque une notification comme lue puis actualise la liste.
  Future<void> read(String id) async {
    try {
      await widget.api.post(
        '/api/notifications/' + id + '/read',
        {},
        query: {'userId': widget.actor},
      );
      if (mounted) setState(() => revision++);
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(e.toString())));
    }
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Wrap(
        children: [
          TextButton(
            onPressed: preference,
            child: Text(m4t(context, 'preferences')),
          ),
          TextButton(
            onPressed: typePreference,
            child: Text(m4t(context, 'typePreferences')),
          ),
          IconButton(
            onPressed: () => setState(() => revision++),
            icon: const Icon(Icons.refresh),
          ),
        ],
      ),
      Expanded(
        child: M4List(
          load: () =>
              widget.api.get('/api/notifications', {'userId': widget.actor}),
          revision: revision,
          row: (n) => Card(
            child: ListTile(
              leading: Icon(
                n['readAt'] == null
                    ? Icons.notifications_active
                    : Icons.notifications_none,
              ),
              title: Text(n['title'].toString()),
              subtitle: Text(n['body'].toString()),
              trailing: n['readAt'] == null
                  ? IconButton(
                      tooltip: m4t(context, 'read'),
                      onPressed: () => read(n['id'].toString()),
                      icon: const Icon(Icons.done),
                    )
                  : null,
            ),
          ),
        ),
      ),
    ],
  );
}
