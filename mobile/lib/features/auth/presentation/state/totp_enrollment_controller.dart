import 'package:flutter/foundation.dart';

import '../../domain/entities/failure.dart';
import '../../domain/entities/login_outcome.dart';
import '../../domain/usecases/auth_usecases.dart';

enum EnrollmentPhase {
  /// Demande du QR code au serveur.
  loading,

  /// QR code affiché, saisie du premier code.
  scan,

  /// TOTP activé : codes de secours à noter avant d'entrer dans l'application.
  recoveryCodes,

  /// Session ouverte : l'application prend le relais.
  done,

  /// Jeton d'étape expiré ou déjà utilisé : retour à la connexion.
  expired,

  /// QR code non obtenu (réseau, serveur) : nouvel essai possible.
  failed,
}

/// Activation initiale du TOTP de l'administrateur (§3.4.1).
///
/// Même choix d'état que les écrans de M2 : un [ChangeNotifier] écouté par `ListenableBuilder`,
/// sans bibliothèque. Toute la logique passe par le cas d'usage [EnrollTotp].
class TotpEnrollmentController extends ChangeNotifier {
  TotpEnrollmentController({
    required this.challenge,
    required this._enrollTotp,
    DateTime Function()? clock,
  }) : _clock = clock ?? DateTime.now;

  final MfaChallenge challenge;
  final EnrollTotp _enrollTotp;
  final DateTime Function() _clock;

  EnrollmentPhase _phase = EnrollmentPhase.loading;
  TotpEnrollment? _enrollment;
  EnrollmentCompleted? _completed;
  String? _error;
  DomainFailure? _failure;
  bool _busy = false;
  bool _codesSaved = false;
  bool _disposed = false;

  EnrollmentPhase get phase => _phase;
  TotpEnrollment? get enrollment => _enrollment;
  List<String> get recoveryCodes => _completed?.recoveryCodes ?? const [];
  String? get error => _error;

  /// Refus à l'origine de [error], pour que l'écran l'affiche dans sa langue.
  DomainFailure? get failure => _failure;
  bool get busy => _busy;

  /// L'administrateur confirme avoir conservé ses codes de secours.
  bool get codesSaved => _codesSaved;

  /// Le secret en groupes de 4 caractères, pour une saisie manuelle sans erreur.
  String get groupedSecret {
    final secret = _enrollment?.secret ?? '';
    return [for (var i = 0; i < secret.length; i += 4) secret.substring(i, (i + 4).clamp(0, secret.length))]
        .join(' ');
  }

  Future<void> start() async {
    if (_busy) return;
    if (_isExpired) return _expire();
    _busy = true;
    _set(EnrollmentPhase.loading);
    try {
      _enrollment = await _enrollTotp.start(challenge);
      _busy = false;
      _set(EnrollmentPhase.scan);
    } on DomainFailure catch (e) {
      _busy = false;
      _fail(e, EnrollmentPhase.failed);
    }
  }

  Future<void> confirm(String code) async {
    if (_busy || _phase != EnrollmentPhase.scan) return;
    if (_isExpired) return _expire();
    _busy = true;
    _set(EnrollmentPhase.scan);
    try {
      _completed = await _enrollTotp.confirm(challenge: challenge, code: code);
      _busy = false;
      _set(EnrollmentPhase.recoveryCodes);
    } on DomainFailure catch (e) {
      _busy = false;
      _fail(e, EnrollmentPhase.scan); // mauvais code : on reste sur la saisie
    }
  }

  set codesSaved(bool value) {
    _codesSaved = value;
    _notify();
  }

  /// Ouvre la session ; possible seulement après confirmation que les codes sont conservés.
  Future<void> finish() async {
    final completed = _completed;
    if (_busy || completed == null || !_codesSaved) return;
    _busy = true;
    _notify();
    try {
      await _enrollTotp.finish(completed);
      _busy = false;
      _set(EnrollmentPhase.done);
    } on DomainFailure catch (e) {
      _busy = false;
      _set(EnrollmentPhase.recoveryCodes, error: e.message, failure: e);
    }
  }

  bool get _isExpired => !_clock().isBefore(challenge.expiresAt);

  static const _expired = DomainFailure(
      code: 'CHALLENGE_EXPIRED', message: 'Session expirée : reconnectez-vous.', statusCode: 401);

  void _expire() => _set(EnrollmentPhase.expired, error: _expired.message, failure: _expired);

  void _fail(DomainFailure e, EnrollmentPhase otherwise) {
    // 401 : jeton d'étape expiré, déjà utilisé ou verrouillé après trop d'essais.
    if (e.isUnauthenticated) return _set(EnrollmentPhase.expired, error: e.message, failure: e);
    _set(otherwise, error: e.isNetwork ? 'Connexion impossible. Vérifiez le réseau.' : e.message, failure: e);
  }

  void _set(EnrollmentPhase phase, {String? error, DomainFailure? failure}) {
    _phase = phase;
    _error = error;
    _failure = error == null ? null : failure;
    _notify();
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
