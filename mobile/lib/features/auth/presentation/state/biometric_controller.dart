import 'package:flutter/foundation.dart';

import '../../domain/entities/failure.dart';
import '../../domain/entities/session.dart';
import '../../domain/repositories/biometrics.dart';

/// Raison du retour à la connexion classique (message `m1.biometric.failure.<nom>`).
enum UnlockFailure { unavailable, refused, sessionExpired, network }

/// Déverrouillage biométrique (§3.1.1) : verrou au lancement, proposition après la première
/// connexion, activation depuis le profil.
///
/// Le verrou protège une session déjà enregistrée ; il ne remplace jamais le serveur, qui accepte
/// ou refuse le refresh token.
class BiometricController extends ChangeNotifier {
  BiometricController({required this._authenticator, required this._preferences, required this._refresh});

  final BiometricAuthenticator _authenticator;
  final BiometricPreferences _preferences;

  /// Renouvelle la session enregistrée par `/auth/refresh` ; null si le serveur la refuse.
  final Future<Session?> Function() _refresh;

  String? _userId;
  bool _available = false, _enabled = false, _offering = false, _busy = false, _locked = false;
  UnlockFailure? _failure;
  bool _disposed = false;

  bool get available => _available;
  bool get enabled => _enabled;

  /// Proposer l'activation à l'utilisateur qui vient de se connecter.
  bool get offering => _offering;
  bool get busy => _busy;

  /// Une session est enregistrée mais attend l'empreinte ou le visage.
  bool get locked => _locked;
  UnlockFailure? get failure => _failure;

  /// Au lancement : vrai si cette session ne doit pas s'ouvrir sans déverrouillage.
  Future<bool> lock(String userId) async {
    try {
      _locked = await _preferences.enabledFor() == userId;
    } on Exception {
      // Choix illisible : dans le doute, ne pas ouvrir la session.
      _locked = true;
    }
    return _locked;
  }

  /// Demande l'empreinte ou le visage, puis renouvelle la session. En cas d'échec ou
  /// d'annulation, [locked] retombe et l'écran de connexion s'affiche, session toujours fermée.
  Future<bool> unlock(BiometricPrompt prompt) async {
    if (!_locked || _busy) return false;
    _busy = true;
    _failure = null;
    try {
      if (!await _authenticator.isAvailable()) {
        _failure = UnlockFailure.unavailable;
      } else if (!await _authenticator.authenticate(prompt)) {
        _failure = UnlockFailure.refused;
      } else if (await _refresh() == null) {
        _failure = UnlockFailure.sessionExpired;
      }
    } on DomainFailure catch (e) {
      _failure = e.isNetwork ? UnlockFailure.network : UnlockFailure.sessionExpired;
    } on Exception {
      _failure = UnlockFailure.refused;
    }
    _busy = false;
    _locked = false;
    // Succès : l'application remplace déjà l'écran ; notifier ferait clignoter la connexion.
    if (_failure != null) _notify();
    return _failure == null;
  }

  /// Session ouverte. [justSignedIn] : par une connexion, pas par une restauration.
  Future<void> sessionOpened(String userId, {required bool justSignedIn}) async {
    _userId = userId;
    _locked = false;
    _failure = null;
    var available = false, enabled = false, offering = false;
    try {
      available = await _authenticator.isAvailable();
      enabled = await _preferences.enabledFor() == userId;
      offering = justSignedIn && available && !enabled && await _preferences.offeredTo() != userId;
    } on Exception {
      // Coffre indisponible : option simplement absente.
    }
    if (_userId != userId) return; // déconnecté entre-temps
    _available = available;
    _enabled = enabled;
    _offering = offering;
    _notify();
  }

  void sessionClosed() {
    _userId = null;
    _available = _enabled = _offering = false;
    _notify();
  }

  /// L'activation exige une vérification réussie : un tiers ne peut pas l'activer à sa place.
  Future<bool> enable(BiometricPrompt prompt) => _change((userId) async {
        if (!await _authenticator.authenticate(prompt) || _userId != userId) return false;
        await _preferences.enable(userId);
        _enabled = true;
        await _closeOffer(userId);
        return true;
      });

  Future<bool> disable() => _change((_) async {
        await _preferences.disable();
        _enabled = false;
        return true;
      });

  /// « Plus tard » : l'option reste dans le profil.
  Future<bool> dismissOffer() => _change((userId) async {
        await _closeOffer(userId);
        return true;
      });

  /// À la déconnexion : la prochaine personne repart de la connexion classique.
  Future<void> forget() async {
    _enabled = false;
    await _preferences.disable();
  }

  Future<void> _closeOffer(String userId) async {
    _offering = false;
    await _preferences.markOffered(userId);
  }

  Future<bool> _change(Future<bool> Function(String userId) action) async {
    final userId = _userId;
    if (userId == null || _busy) return false;
    _busy = true;
    _notify();
    try {
      return await action(userId);
    } on Exception {
      return false;
    } finally {
      _busy = false;
      _notify();
    }
  }

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
