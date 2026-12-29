import 'dart:async';

import 'package:flutter/foundation.dart';

import '../../domain/entities/failure.dart';

/// État commun des formulaires d'authentification : un seul envoi à la fois et le dernier refus.
/// Les règles restent dans les cas d'usage, appelés par [run].
class AuthFormController extends ChangeNotifier {
  bool _busy = false;
  bool _disposed = false;
  DomainFailure? _failure;

  bool get busy => _busy;
  DomainFailure? get failure => _failure;

  /// Vrai si [action] a réussi. Un second appel pendant l'envoi est ignoré.
  Future<bool> run(Future<void> Function() action) async {
    if (_busy) return false;
    _busy = true;
    _failure = null;
    notify();
    try {
      await action();
      return true;
    } on DomainFailure catch (e) {
      _failure = e;
      return false;
    } catch (e, stack) {
      // Réponse illisible, coffre de session indisponible... : signalé, et l'écran reste utilisable.
      FlutterError.reportError(FlutterErrorDetails(exception: e, stack: stack, library: 'auth'));
      _failure = const DomainFailure(code: 'UNEXPECTED', message: 'Erreur inattendue. Réessayez.');
      return false;
    } finally {
      _busy = false;
      notify();
    }
  }

  void clearFailure() {
    _failure = null;
    notify();
  }

  @protected
  void notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}

/// Attente avant de redemander un code. Le serveur en envoie un par minute au plus et ignore les
/// autres demandes sans le dire : le bouton reste donc inactif pendant ce temps.
class CodeCooldown extends ChangeNotifier {
  static const seconds = 60;

  Timer? _timer;
  int _remaining = 0;

  int get remaining => _remaining;
  bool get active => _remaining > 0;

  void start() {
    _timer?.cancel();
    _remaining = seconds;
    _timer = Timer.periodic(const Duration(seconds: 1), (timer) {
      _remaining--;
      if (_remaining <= 0) timer.cancel();
      notifyListeners();
    });
    notifyListeners();
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }
}
