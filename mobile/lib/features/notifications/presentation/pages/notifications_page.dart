import 'package:material_ui/material_ui.dart';

import '../../../../core/api_client.dart';

class NotificationsPage extends StatefulWidget {
  const NotificationsPage({super.key, required this.api});
  final EduDriveApi api;
  @override
  State<NotificationsPage> createState() => _NotificationsPageState();
}

class _NotificationsPageState extends State<NotificationsPage> {
  final userId = TextEditingController();
  Future<List<dynamic>>? items;
  bool push = true;
  bool email = true;

  Future<void> _load() async {
    if (userId.text.trim().isEmpty) return;
    try {
      final response = await widget.api.get(
        '/api/notifications',
        query: {'userId': userId.text.trim()},
      ) as List<dynamic>;
      final saved = await widget.api.get(
        '/api/notifications/preferences',
        query: {'userId': userId.text.trim()},
      ) as List<dynamic>;
      final values = <String, bool>{
        for (final item in saved)
          if (item is Map) '${item['channel']}': item['enabled'] == true,
      };
      if (mounted) {
        setState(() {
          items = Future.value(response);
          push = values['PUSH'] ?? true;
          email = values['EMAIL'] ?? true;
        });
      }
    } catch (error) {
      if (mounted) setState(() => items = Future.error(error));
    }
  }

  Future<void> _savePreference(String channel, bool enabled) async {
    if (userId.text.trim().isEmpty) return;
    final messenger = ScaffoldMessenger.of(context);
    try {
      await widget.api.put(
        '/api/notifications/preferences',
        {'channel': channel, 'enabled': enabled},
        query: {'userId': userId.text.trim()},
      );
    } catch (error) {
      if (mounted) {
        messenger.showSnackBar(
          SnackBar(content: Text('Préférence non enregistrée : $error')),
        );
      }
    }
  }

  @override
  Widget build(BuildContext context) => ListView(
    padding: const EdgeInsets.all(16),
    children: [
      TextField(
        controller: userId,
        decoration: InputDecoration(
          labelText: 'Identifiant utilisateur',
          suffixIcon: IconButton(
            onPressed: _load,
            icon: const Icon(Icons.refresh),
          ),
        ),
      ),
      const SizedBox(height: 8),
      SwitchListTile(
        title: const Text('Notifications push'),
        value: push,
        onChanged: (value) {
          setState(() => push = value);
          _savePreference('PUSH', value);
        },
      ),
      SwitchListTile(
        title: const Text('Notifications email'),
        value: email,
        onChanged: (value) {
          setState(() => email = value);
          _savePreference('EMAIL', value);
        },
      ),
      const Divider(),
      if (items == null)
        const Text(
          'Saisissez votre identifiant pour afficher le centre de notifications.',
        )
      else
        FutureBuilder<List<dynamic>>(
          future: items,
          builder: (context, snapshot) {
            if (snapshot.connectionState == ConnectionState.waiting) {
              return const Center(child: CircularProgressIndicator());
            }
            if (snapshot.hasError) {
              return Text('API indisponible : ${snapshot.error}');
            }
            final notifications = snapshot.data ?? [];
            if (notifications.isEmpty) {
              return const Text('Aucune notification.');
            }
            return Column(
              children: notifications.map((value) {
                final n = Map<String, dynamic>.from(value as Map);
                return Card(
                  child: ListTile(
                    leading: Icon(
                      n['readAt'] == null
                          ? Icons.markunread
                          : Icons.drafts_outlined,
                    ),
                    title: Text('${n['title']}'),
                    subtitle: Text('${n['body']}'),
                    onTap: n['readAt'] == null
                        ? () async {
                            final messenger = ScaffoldMessenger.of(context);
                            try {
                              await widget.api.post(
                                '/api/notifications/${n['id']}/read',
                                {},
                                query: {'userId': userId.text.trim()},
                              );
                              await _load();
                            } catch (error) {
                              if (mounted) {
                                messenger.showSnackBar(
                                  SnackBar(
                                    content: Text(
                                      'Notification non mise à jour : $error',
                                    ),
                                  ),
                                );
                              }
                            }
                          }
                        : null,
                  ),
                );
              }).toList(),
            );
          },
        ),
    ],
  );
}
