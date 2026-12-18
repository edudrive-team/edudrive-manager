import 'dart:convert';

import 'package:material_ui/material_ui.dart';

import '../../../../core/api_client.dart';

class CommunicationPage extends StatefulWidget {
  const CommunicationPage({super.key, required this.api});
  final EduDriveApi api;
  @override
  State<CommunicationPage> createState() => _CommunicationPageState();
}

class _CommunicationPageState extends State<CommunicationPage>
    with SingleTickerProviderStateMixin {
  late final TabController tabs = TabController(length: 3, vsync: this);
  final userId = TextEditingController();
  final otherId = TextEditingController();
  final contextId = TextEditingController();
  final messageText = TextEditingController();
  final feedbackText = TextEditingController();
  final lessonId = TextEditingController();
  final alertDetails = TextEditingController();
  final area = TextEditingController();
  String contextType = 'DOSSIER';
  String alertType = 'EMERGENCY';
  int rating = 5;
  List<dynamic> messages = [];
  List<dynamic> feedbacks = [];
  List<dynamic> alerts = [];
  bool loadingMessages = false;

  String get _contextPath =>
      '/api/communication/conversations/$contextType/${contextId.text.trim()}';

  Future<void> _loadConversation() async {
    if (contextId.text.trim().isEmpty || userId.text.trim().isEmpty) return;
    setState(() => loadingMessages = true);
    try {
      final result = await widget.api.get(
        _contextPath,
        query: {'userId': userId.text.trim()},
      ) as List<dynamic>;
      if (mounted) {
        setState(() {
          messages = result;
          loadingMessages = false;
        });
      }
    } catch (error) {
      if (mounted) {
        setState(() {
          loadingMessages = false;
        });
      }
      _snack('Conversation indisponible : $error');
    }
  }

  Future<void> _sendMessage() async {
    if ([
      userId.text,
      otherId.text,
      contextId.text,
      messageText.text,
    ].any((value) => value.trim().isEmpty)) {
      _snack('Renseignez les identifiants, le contexte et le message.');
      return;
    }
    final key = base64Url.encode(
      utf8.encode('${userId.text}:${DateTime.now().microsecondsSinceEpoch}'),
    );
    try {
      await widget.api.post(
        '$_contextPath/messages',
        {
          'senderId': userId.text.trim(),
          'recipientId': otherId.text.trim(),
          'body': messageText.text.trim(),
        },
        headers: {'Idempotency-Key': key},
      );
      messageText.clear();
      await _loadConversation();
    } catch (error) {
      _snack('Message non envoyé : $error');
    }
  }

  Future<void> _markRead(Map<String, dynamic> message) async {
    if (message['readAt'] != null ||
        message['recipientId'] != userId.text.trim()) {
      return;
    }
    try {
      await widget.api.post(
        '/api/communication/messages/${message['id']}/read',
        {},
        query: {'userId': userId.text.trim()},
      );
      await _loadConversation();
    } catch (error) {
      _snack('Message non mis à jour : $error');
    }
  }

  Future<void> _submitFeedback() async {
    if (userId.text.trim().isEmpty || otherId.text.trim().isEmpty) {
      _snack('Renseignez votre identifiant et celui du destinataire.');
      return;
    }
    try {
      await widget.api.post('/api/communication/feedback', {
        'authorId': userId.text.trim(),
        'targetId': otherId.text.trim(),
        'lessonReference': lessonId.text.trim().isEmpty
            ? null
            : lessonId.text.trim(),
        'rating': rating,
        'comment': feedbackText.text.trim(),
      });
      feedbackText.clear();
      _snack('Feedback enregistré.');
    } catch (error) {
      _snack('Feedback non enregistré : $error');
    }
  }

  Future<void> _loadFeedback() async {
    if (lessonId.text.trim().isEmpty) {
      _snack('Indiquez une leçon pour consulter ses feedbacks.');
      return;
    }
    try {
      final result = await widget.api.get(
        '/api/communication/lessons/${lessonId.text.trim()}/feedback',
      ) as List<dynamic>;
      if (mounted) setState(() => feedbacks = result);
    } catch (error) {
      _snack('Feedbacks indisponibles : $error');
    }
  }

  Future<void> _createAlert() async {
    if (userId.text.trim().isEmpty || alertDetails.text.trim().isEmpty) {
      _snack('Renseignez votre identifiant et le détail de l’alerte.');
      return;
    }
    try {
      await widget.api.post('/api/communication/alerts', {
        'creatorId': userId.text.trim(),
        'alertType': alertType,
        'lessonReference': lessonId.text.trim().isEmpty
            ? null
            : lessonId.text.trim(),
        'details': alertDetails.text.trim(),
      });
      alertDetails.clear();
      await _loadAlerts();
      _snack('Alerte créée.');
    } catch (error) {
      _snack('Alerte non créée : $error');
    }
  }

  Future<void> _loadAlerts() async {
    try {
      final result = await widget.api.get(
        '/api/communication/alerts/open',
      ) as List<dynamic>;
      if (mounted) setState(() => alerts = result);
    } catch (error) {
      _snack('Alertes indisponibles : $error');
    }
  }

  Future<void> _weather() async {
    if (area.text.trim().isEmpty) return;
    try {
      final result = await widget.api.get(
        '/api/communication/weather',
        query: {'area': area.text.trim()},
      ) as Map;
      _snack(
        '${result['condition']} · ${result['temperatureC']} °C · ${result['area']}',
      );
    } catch (error) {
      _snack('Météo indisponible : $error');
    }
  }

  void _snack(String text) {
    if (mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(text)));
    }
  }

  @override
  void dispose() {
    tabs.dispose();
    userId.dispose();
    otherId.dispose();
    contextId.dispose();
    messageText.dispose();
    feedbackText.dispose();
    lessonId.dispose();
    alertDetails.dispose();
    area.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ListView(
    padding: const EdgeInsets.all(16),
    children: [
      TextField(
        controller: userId,
        decoration: const InputDecoration(
          labelText: 'Mon identifiant utilisateur',
        ),
      ),
      const SizedBox(height: 12),
      TabBar(
        controller: tabs,
        tabs: const [
          Tab(text: 'Messages'),
          Tab(text: 'Feedback'),
          Tab(text: 'Alertes'),
        ],
      ),
      SizedBox(
        height: 560,
        child: TabBarView(
          controller: tabs,
          children: [_messages(), _feedback(), _alerts()],
        ),
      ),
      const Divider(),
      TextField(
        controller: area,
        decoration: InputDecoration(
          labelText: 'Zone météo',
          suffixIcon: IconButton(
            onPressed: _weather,
            icon: const Icon(Icons.cloud_outlined),
          ),
        ),
      ),
    ],
  );

  Widget _messages() => ListView(
    padding: const EdgeInsets.symmetric(vertical: 10),
    children: [
      TextField(
        controller: otherId,
        decoration: const InputDecoration(
          labelText: 'Identifiant du destinataire',
        ),
      ),
      Row(
        children: [
          DropdownButton<String>(
            value: contextType,
            items: const [
              DropdownMenuItem(value: 'DOSSIER', child: Text('Dossier')),
              DropdownMenuItem(value: 'LESSON', child: Text('Leçon')),
            ],
            onChanged: (value) {
              if (value != null) setState(() => contextType = value);
            },
          ),
          const SizedBox(width: 12),
          Expanded(
            child: TextField(
              controller: contextId,
              decoration: const InputDecoration(
                labelText: 'Identifiant du dossier/de la leçon',
              ),
            ),
          ),
        ],
      ),
      TextField(
        controller: messageText,
        maxLines: 2,
        decoration: const InputDecoration(labelText: 'Message'),
      ),
      Row(
        children: [
          FilledButton.icon(
            onPressed: _sendMessage,
            icon: const Icon(Icons.send),
            label: const Text('Envoyer'),
          ),
          const SizedBox(width: 8),
          IconButton(
            onPressed: _loadConversation,
            icon: const Icon(Icons.refresh),
            tooltip: 'Actualiser',
          ),
        ],
      ),
      if (loadingMessages) const LinearProgressIndicator(),
      ...messages.map((value) {
        final item = Map<String, dynamic>.from(value as Map);
        return Card(
          child: ListTile(
            title: Text('${item['body']}'),
            subtitle: Text('${item['senderId']} · ${item['createdAt']}'),
            trailing: Icon(
              item['readAt'] == null ? Icons.markunread : Icons.done_all,
            ),
            onTap: () => _markRead(item),
          ),
        );
      }),
    ],
  );

  Widget _feedback() => ListView(
    padding: const EdgeInsets.symmetric(vertical: 10),
    children: [
      TextField(
        controller: otherId,
        decoration: const InputDecoration(
          labelText: 'Identifiant de la personne évaluée',
        ),
      ),
      TextField(
        controller: lessonId,
        decoration: const InputDecoration(
          labelText: 'Identifiant de leçon (facultatif)',
        ),
      ),
      DropdownButton<int>(
        value: rating,
        items: [1, 2, 3, 4, 5]
            .map(
              (value) =>
                  DropdownMenuItem(value: value, child: Text('$value / 5')),
            )
            .toList(),
        onChanged: (value) {
          if (value != null) setState(() => rating = value);
        },
      ),
      TextField(
        controller: feedbackText,
        maxLines: 3,
        decoration: const InputDecoration(labelText: 'Commentaire'),
      ),
      FilledButton.icon(
        onPressed: _submitFeedback,
        icon: const Icon(Icons.rate_review_outlined),
        label: const Text('Envoyer le feedback'),
      ),
      OutlinedButton.icon(
        onPressed: _loadFeedback,
        icon: const Icon(Icons.refresh),
        label: const Text('Consulter les feedbacks de la leçon'),
      ),
      ...feedbacks.map((value) {
        final f = Map<String, dynamic>.from(value as Map);
        return Card(
          child: ListTile(
            title: Text('${f['rating']} / 5'),
            subtitle: Text('${f['comment'] ?? ''}'),
          ),
        );
      }),
    ],
  );

  Widget _alerts() => ListView(
    padding: const EdgeInsets.symmetric(vertical: 10),
    children: [
      DropdownButton<String>(
        value: alertType,
        items: const [
          DropdownMenuItem(value: 'EMERGENCY', child: Text('Urgence')),
          DropdownMenuItem(value: 'APPROACH', child: Text('Approche')),
          DropdownMenuItem(value: 'FLEET', child: Text('Flotte')),
        ],
        onChanged: (value) {
          if (value != null) setState(() => alertType = value);
        },
      ),
      TextField(
        controller: lessonId,
        decoration: const InputDecoration(
          labelText: 'Identifiant de leçon (facultatif)',
        ),
      ),
      TextField(
        controller: alertDetails,
        maxLines: 3,
        decoration: const InputDecoration(labelText: 'Détail de l’alerte'),
      ),
      FilledButton.icon(
        onPressed: _createAlert,
        icon: const Icon(Icons.sos),
        label: const Text('Créer une alerte'),
      ),
      OutlinedButton.icon(
        onPressed: _loadAlerts,
        icon: const Icon(Icons.refresh),
        label: const Text('Voir les alertes ouvertes'),
      ),
      ...alerts.map((value) {
        final alert = Map<String, dynamic>.from(value as Map);
        return Card(
          child: ListTile(
            leading: const Icon(Icons.warning_amber),
            title: Text('${alert['alertType']}'),
            subtitle: Text('${alert['details']} · ${alert['status']}'),
            trailing: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                IconButton(
                  icon: const Icon(Icons.visibility_outlined),
                  tooltip: 'Accuser réception',
                  onPressed: () async {
                    try {
                      await widget.api.post(
                        '/api/communication/alerts/${alert['id']}/acknowledge',
                        {},
                      );
                      await _loadAlerts();
                    } catch (error) {
                      _snack('Alerte non mise à jour : $error');
                    }
                  },
                ),
                IconButton(
                  icon: const Icon(Icons.check),
                  tooltip: 'Résoudre',
                  onPressed: () async {
                    try {
                      await widget.api.post(
                        '/api/communication/alerts/${alert['id']}/resolve',
                        {},
                      );
                      await _loadAlerts();
                    } catch (error) {
                      _snack('Alerte non résolue : $error');
                    }
                  },
                ),
              ],
            ),
          ),
        );
      }),
    ],
  );
}
