import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../booking/presentation/state/async_controller.dart';
import '../../domain/entities/failure.dart';

/// Briques communes aux écrans de M1 (auth, forfaits, administration).

/// Message affiché pour un refus ou une panne : le serveur rédige déjà ses messages en français.
String failureMessage(Object? error) => switch (error) {
      DomainFailure(isNetwork: true) => 'Connexion impossible. Vérifiez le réseau.',
      DomainFailure(isForbidden: true) => 'Accès refusé pour votre rôle.',
      DomainFailure(isUnauthenticated: true) => 'Session expirée : reconnectez-vous.',
      DomainFailure(:final message) => message,
      _ => 'Erreur inattendue. Réessayez.',
    };

/// Durée en minutes entières : « 12 h 30 », « 45 min », « 2 h ».
String formatMinutes(int minutes) {
  final sign = minutes < 0 ? '−' : '';
  final m = minutes.abs();
  if (m < 60) return '$sign$m min';
  final h = m ~/ 60, rest = m % 60;
  return rest == 0 ? '$sign$h h' : '$sign$h h ${rest.toString().padLeft(2, '0')}';
}

/// Mouvement signé : « +2 h », « −1 h 30 ».
String formatDelta(int minutes) => minutes > 0 ? '+${formatMinutes(minutes)}' : formatMinutes(minutes);

String formatDate(DateTime date) => DateFormat('dd/MM/yyyy').format(date);

String formatDateTime(DateTime instant) => DateFormat('dd/MM/yyyy HH:mm').format(instant.toLocal());

/// Chargement d'une donnée avec [AsyncController] (même gestion d'état que M2) :
/// indicateur, message d'erreur avec nouvel essai, puis [builder].
class M1AsyncView<T> extends StatefulWidget {
  const M1AsyncView({super.key, required this.load, required this.builder, this.identity = ''});

  final Future<T> Function() load;
  final Widget Function(BuildContext context, T data, Future<void> Function() reload) builder;

  /// Changer d'identité relance le chargement (ex. autre élève).
  final Object identity;

  @override
  State<M1AsyncView<T>> createState() => _M1AsyncViewState<T>();
}

class _M1AsyncViewState<T> extends State<M1AsyncView<T>> {
  final controller = AsyncController<T>();

  Future<void> reload() => controller.load(widget.load);

  @override
  void initState() {
    super.initState();
    reload();
  }

  @override
  void didUpdateWidget(covariant M1AsyncView<T> old) {
    super.didUpdateWidget(old);
    if (old.identity != widget.identity) reload();
  }

  @override
  void dispose() {
    controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          // Un rechargement garde l'ancien contenu affiché (RefreshIndicator montre l'attente).
          if (controller.error != null && !controller.loading) {
            return FailureView(error: controller.error!, onRetry: reload);
          }
          if (controller.loading && controller.data == null) {
            return const Center(
              child: Padding(
                padding: EdgeInsets.all(32),
                child: CircularProgressIndicator(semanticsLabel: 'Chargement'),
              ),
            );
          }
          return widget.builder(context, controller.data as T, reload);
        },
      );
}

class FailureView extends StatelessWidget {
  const FailureView({super.key, required this.error, this.onRetry});
  final Object error;
  final VoidCallback? onRetry;

  @override
  Widget build(BuildContext context) => Center(
        child: Padding(
          padding: const EdgeInsets.all(24),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              const Icon(Icons.info_outline, size: 32),
              const SizedBox(height: 12),
              Text(failureMessage(error), textAlign: TextAlign.center),
              if (onRetry != null)
                Padding(
                  padding: const EdgeInsets.only(top: 12),
                  child: OutlinedButton.icon(
                    onPressed: onRetry,
                    icon: const Icon(Icons.refresh),
                    label: const Text('Réessayer'),
                  ),
                ),
            ],
          ),
        ),
      );
}

/// Texte vide centré (« Aucun élève trouvé »...).
class EmptyView extends StatelessWidget {
  const EmptyView(this.message, {super.key, this.icon = Icons.inbox_outlined});
  final String message;
  final IconData icon;

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.all(32),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 40, color: Theme.of(context).colorScheme.outline),
            const SizedBox(height: 12),
            Text(message, textAlign: TextAlign.center),
          ],
        ),
      );
}
