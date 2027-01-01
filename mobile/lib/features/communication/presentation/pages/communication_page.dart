import 'package:material_ui/material_ui.dart';

import '../../domain/repositories/communication_repository.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/network/logical_command.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../widgets/m4_widgets.dart';

/// Présente les conversations, les retours, les alertes et la météo.
class CommunicationPage extends StatefulWidget {
  const CommunicationPage({super.key, required this.api, this.role});
  final CommunicationRepository api;
  final UserRole? role;
  @override
  State<CommunicationPage> createState() => _CommunicationPageState();
}

/// Gère les formulaires et actualise les alertes après une action.
class _CommunicationPageState extends State<CommunicationPage> {
  int revision = 0;

  /// Prépare les données du message, du retour ou de l'alerte.
  Future<void> command(String type) async {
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
      _ => const [
        M4Field('alertType', options: ['EMERGENCY', 'APPROACH', 'FLEET']),
        M4Field('details'),
        M4Field('latitude', number: true, optional: true),
        M4Field('longitude', number: true, optional: true),
        M4Field('contextId', optional: true),
      ],
    };
    final ok = await m4Form(context, type, fields, (v, key) {
      if (type == 'message') {
        return widget.api.post(
          '/api/communication/conversations/${v['contextType']}/${v['contextId']}/messages',
          {'recipientId': v['recipientId'], 'body': v['body']},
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

  /// Charge une conversation ou la météo de la ville saisie.
  Future<void> lookup(String type) async {
    final isWeather = type == 'weather';
    (String, String)? selected;
    Object? snapshot;
    final ok = await m4Form(
      context,
      type,
      isWeather
          ? const [M4Field('area')]
          : const [
              M4Field('contextType', options: ['LESSON', 'DOSSIER']),
              M4Field('contextId'),
            ],
      (values, _) async {
        if (isWeather) {
          snapshot = await widget.api.get('/api/communication/weather', {
            'area': values['area'].toString(),
          });
        } else {
          selected = (
            values['contextType'].toString(),
            values['contextId'].toString(),
          );
        }
      },
    );
    if (!ok || !mounted) return;
    if (selected case final selection?) {
      openConversation(selection.$1, selection.$2);
    } else if (snapshot case final Map weather) {
      await showDialog<void>(
        context: context,
        builder: (context) => AlertDialog(
          title: Text(m4t(context, 'weather')),
          content: Text(
            "${weather['area']} · ${weather['condition']} · ${weather['temperatureC']} °C",
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context),
              child: Text(context.t('close')),
            ),
          ],
        ),
      );
    }
  }

  void openConversation(String type, String id) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (context) =>
            ConversationPage(api: widget.api, type: type, id: id),
      ),
    );
  }

  /// Met à jour l'état d'une alerte et recharge la liste.
  Future<void> update(String id, String state) async {
    try {
      await widget.api.post('/api/communication/alerts/$id/$state', {});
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
      if (widget.role == UserRole.student)
        ListTile(
          leading: const Icon(Icons.forum_outlined),
          title: Text(context.t('ux.fileContext')),
          trailing: const Icon(Icons.chevron_right),
          onTap: () =>
              openConversation('DOSSIER', M2Scope.of(context).session.actorId),
        ),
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
        ],
      ),
      Expanded(
        child: M4List(
          load: () => widget.api.get(
            widget.role?.isBackOffice == true
                ? '/api/communication/alerts/open'
                : '/api/communication/alerts',
          ),
          revision: revision,
          row: (a) => Card(
            child: ListTile(
              title: Text(a['alertType'].toString()),
              subtitle: Text('${a['details']} · ${a['status']}'),
              trailing:
                  widget.role?.isBackOffice == true && a['status'] != 'RESOLVED'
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

class ConversationPage extends StatefulWidget {
  const ConversationPage({
    super.key,
    required this.api,
    required this.type,
    required this.id,
    this.recipientId,
  });
  final CommunicationRepository api;
  final String type, id;
  final String? recipientId;
  @override
  State<ConversationPage> createState() => _ConversationPageState();
}

class _ConversationPageState extends State<ConversationPage> {
  final input = TextEditingController();
  bool pending = false;
  int revision = 0;
  String? command;
  Object? error;

  String get path =>
      '/api/communication/conversations/${widget.type}/${widget.id}';

  @override
  void dispose() {
    input.dispose();
    super.dispose();
  }

  Future<void> send(String recipient) async {
    final text = input.text.trim();
    if (text.isEmpty || pending) return;
    setState(() {
      pending = true;
      error = null;
    });
    try {
      await widget.api.post('$path/messages', {
        'recipientId': recipient,
        'body': text,
      }, key: command ??= newCommandId());
      if (!mounted) return;
      input.clear();
      command = null;
      setState(() => revision++);
    } catch (failure) {
      error = failure;
    } finally {
      if (mounted) setState(() => pending = false);
    }
  }

  @override
  Widget build(BuildContext context) {
    final actor = M2Scope.of(context).session.actorId;
    return AppScaffold(
      title: Text(
        context.t(
          widget.type == 'DOSSIER' ? 'ux.fileContext' : 'ux.lessonContext',
        ),
      ),
      body: AsyncPanel<dynamic>(
        revision: revision,
        load: () => widget.api.get(path),
        builder: (data) {
          final messages = (data as List).whereType<Map>().toList()
            ..sort(
              (a, b) => a['createdAt'].toString().compareTo(
                b['createdAt'].toString(),
              ),
            );
          final counterparts = {
            for (final item in messages)
              (item['senderId'] == actor
                      ? item['recipientId']
                      : item['senderId'])
                  .toString(),
          }..removeWhere((id) => id == 'null' || id == actor);
          final recipient =
              widget.recipientId ??
              (counterparts.length == 1 ? counterparts.single : null);
          return Column(
            children: [
              Expanded(
                child: RefreshIndicator(
                  onRefresh: () async => setState(() => revision++),
                  child: ListView(
                    physics: const AlwaysScrollableScrollPhysics(),
                    padding: const EdgeInsets.all(14),
                    children: [
                      if (messages.isEmpty)
                        EmptyState(
                          context.t('ux.noMessages'),
                          icon: Icons.chat_bubble_outline,
                        ),
                      for (final item in messages)
                        _bubble(context, item, actor),
                    ],
                  ),
                ),
              ),
              if (error != null) ErrorPanel(error: error!),
              if (recipient != null)
                Padding(
                  padding: const EdgeInsets.fromLTRB(14, 8, 14, 12),
                  child: Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        child: TextField(
                          controller: input,
                          readOnly: pending,
                          maxLength: 3000,
                          maxLines: 3,
                          minLines: 1,
                          decoration: InputDecoration(
                            labelText: m4t(context, 'body'),
                          ),
                          onChanged: (_) => command = null,
                        ),
                      ),
                      const SizedBox(width: 8),
                      IconButton.filled(
                        tooltip: context.t('ux.send'),
                        onPressed: pending ? null : () => send(recipient),
                        icon: const Icon(Icons.send_outlined),
                      ),
                    ],
                  ),
                ),
            ],
          );
        },
      ),
    );
  }

  Widget _bubble(BuildContext context, Map item, String actor) {
    final mine = item['senderId'] == actor;
    final theme = Theme.of(context);
    return Align(
      alignment: mine
          ? AlignmentDirectional.centerEnd
          : AlignmentDirectional.centerStart,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: 460),
        child: Padding(
          padding: EdgeInsetsDirectional.only(
            start: mine ? 32 : 0,
            end: mine ? 0 : 32,
          ),
          child: Card(
            color: mine
                ? theme.colorScheme.secondaryContainer
                : theme.colorScheme.surface,
            child: Padding(
              padding: const EdgeInsets.all(14),
              child: Text(item['body']?.toString() ?? ''),
            ),
          ),
        ),
      ),
    );
  }
}
