import '../../domain/entities/login_outcome.dart';
import '../../domain/usecases/auth_usecases.dart';
import 'auth_form_controller.dart';

enum LoginStep {
  /// Identifiant et mot de passe.
  credentials,

  /// Administrateur : code TOTP ou code de secours.
  totp,

  /// Administrateur sans second facteur : l'activer d'abord.
  enrollment,

  /// Session ouverte : l'application prend le relais.
  done,
}

class LoginController extends AuthFormController {
  LoginController({required this._login, required this._googleLogin, required this._verifySecondFactor});

  final Login _login;
  final GoogleLogin _googleLogin;
  final VerifySecondFactor _verifySecondFactor;

  LoginStep _step = LoginStep.credentials;
  MfaChallenge? _challenge;

  LoginStep get step => _step;
  MfaChallenge? get challenge => _challenge;

  Future<void> submit({required String identifier, required String password}) => run(() async {
        _proceed(await _login(identifier: identifier, password: password));
      });

  /// Résultat de la connexion Google : null si elle est annulée ou refusée (voir [failure]).
  Future<LoginOutcome?> submitGoogle() async {
    LoginOutcome? outcome;
    await run(() async {
      outcome = await _googleLogin();
      if (outcome != null) _proceed(outcome!);
    });
    return outcome;
  }

  /// Second facteur demandé depuis un autre écran (inscription avec le compte Google d'un admin).
  void continueWith(SecondFactorRequired outcome) {
    clearFailure();
    _proceed(outcome);
    notify();
  }

  void _proceed(LoginOutcome outcome) {
    switch (outcome) {
      case SignedIn():
        _step = LoginStep.done;
      case SecondFactorRequired(:final challenge):
        _challenge = challenge;
        _step = challenge.step == SecondFactorStep.totp ? LoginStep.totp : LoginStep.enrollment;
    }
  }

  Future<void> verify(String code) async {
    final challenge = _challenge;
    if (challenge == null) return;
    final ok = await run(() async {
      await _verifySecondFactor(challenge: challenge, code: code);
      _step = LoginStep.done;
    });
    final refusal = failure;
    if (ok || refusal == null) return;
    // Mauvais code : on reste sur la saisie. Autre 401 (étape expirée, compte bloqué) : on
    // recommence depuis le mot de passe, en gardant le message.
    if (refusal.isUnauthenticated && refusal.code != 'INVALID_TOTP_CODE') _toCredentials();
  }

  /// Abandon du second facteur ou de son activation.
  void restart() {
    if (busy) return;
    clearFailure();
    _toCredentials();
  }

  void _toCredentials() {
    _challenge = null;
    _step = LoginStep.credentials;
    notify();
  }
}
