import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/entities/login_outcome.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/login_controller.dart';
import '../widgets/auth_form.dart';
import '../widgets/google_sign_in_button.dart';
import 'activation_page.dart';
import 'forgot_password_page.dart';
import 'register_page.dart';
import 'totp_enrollment_page.dart';
import '../widgets/m1_widgets.dart';

/// Connexion par email ou téléphone, puis second facteur pour un administrateur : code TOTP (ou de
/// secours), ou [TotpEnrollmentPage] s'il ne l'a pas encore activé.
///
/// L'écran ne navigue pas après la connexion : l'application écoute
/// `AuthRepository.sessionChanges` et remplace ses écrans.
class LoginPage extends StatefulWidget {
  const LoginPage({super.key, required this.auth, this.actions = const []});

  final AuthUseCases auth;

  /// Actions de la barre de titre (menu des langues de l'application).
  final List<Widget> actions;

  @override
  State<LoginPage> createState() => _LoginPageState();
}

class _LoginPageState extends State<LoginPage> {
  /// Code de l'application (6 chiffres) ou code de secours (ABCD-EF23).
  static final _secondFactorFormat = RegExp(
    r'^(?:\d{6}|[A-Za-z0-9]{4}-?[A-Za-z0-9]{4})$',
  );

  late final controller = LoginController(
    login: widget.auth.login,
    googleLogin: widget.auth.googleLogin,
    verifySecondFactor: widget.auth.verifySecondFactor,
  );
  final form = GlobalKey<FormState>(), codeForm = GlobalKey<FormState>();
  final identifier = TextEditingController(),
      password = TextEditingController(),
      code = TextEditingController();

  @override
  void dispose() {
    controller.dispose();
    for (final c in [identifier, password, code]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    code.clear();
    await controller.submit(
      identifier: identifier.text,
      password: password.text,
    );
    // Le mot de passe ne reste pas en mémoire pendant le second facteur.
    if (mounted && controller.step != LoginStep.credentials) password.clear();
  }

  Future<void> _google() async {
    final messenger = ScaffoldMessenger.of(context);
    final cancelled = context.t('m1.google.cancelled'),
        created = context.t('m1.google.created');
    final outcome = await controller.submitGoogle();
    if (outcome == null && controller.failure == null) {
      return showGoogleMessage(messenger, cancelled);
    }
    if (outcome is SignedIn && outcome.accountCreated) {
      showGoogleMessage(messenger, created);
    }
    if (mounted && outcome is SecondFactorRequired) password.clear();
  }

  Future<void> _register() async {
    final outcome = await _open<SecondFactorRequired>(
      RegisterPage(
        registerStudent: widget.auth.registerStudent,
        activateAccount: widget.auth.activateAccount,
        offeredCategories: widget.auth.offeredCategories,
        googleLogin: widget.auth.googleLogin,
      ),
    );
    if (outcome == null || !mounted) return;
    password.clear();
    code.clear();
    controller.continueWith(outcome);
  }

  Future<void> verify() async {
    if (codeForm.currentState!.validate()) await controller.verify(code.text);
  }

  Future<T?> _open<T>(Widget page) =>
      Navigator.push<T>(context, MaterialPageRoute<T>(builder: (_) => page));

  Future<void> _forgot() async {
    final changed = await _open<bool>(
      ForgotPasswordPage(
        resetPassword: widget.auth.resetPassword,
        identifier: identifier.text.trim(),
      ),
    );
    if (changed != true || !mounted) return;
    password.clear();
    controller.clearFailure();
    ScaffoldMessenger.of(context)
        .showSnackBar(SnackBar(content: Text(context.t('m1.reset.done'))));
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: controller,
    builder: (context, _) => switch (controller.step) {
      LoginStep.enrollment => TotpEnrollmentPage(
        challenge: controller.challenge!,
        enrollTotp: widget.auth.enrollTotp,
        onCancel: controller.restart,
      ),
      LoginStep.totp => PopScope(
        canPop: false,
        onPopInvokedWithResult: (didPop, _) {
          if (!didPop) controller.restart();
        },
        child: _secondFactor(context),
      ),
      LoginStep.credentials || LoginStep.done => _credentials(context),
    },
  );

  Widget _credentials(BuildContext context) {
    final idle = !controller.busy && controller.step == LoginStep.credentials;
    return AuthScaffold(
      title: context.t('m1.login.title'),
      brandHero: true,
      actions: widget.actions,
      children: [
        Form(
          key: form,
          child: Column(
            children: [
              IdentifierField(controller: identifier, enabled: idle),
              const SizedBox(height: 12),
              PasswordField(
                controller: password,
                enabled: idle,
                label: context.t('m1.auth.password'),
                onSubmitted: submit,
              ),
            ],
          ),
        ),
        AuthSubmit(
          controller: controller,
          enabled: idle,
          label: context.t('m1.login.submit'),
          onPressed: submit,
        ),
        if (controller.failure?.code == 'ACCOUNT_NOT_ACTIVATED')
          Padding(
            padding: const EdgeInsets.only(top: 8),
            child: OutlinedButton(
              onPressed: () => _open<void>(
                ActivationPage(
                  activateAccount: widget.auth.activateAccount,
                  identifier: identifier.text.trim(),
                  password: password.text,
                ),
              ),
              child: Text(context.t('m1.login.activate')),
            ),
          ),
        if (widget.auth.googleLogin.isAvailable)
          GoogleSignInButton(onPressed: idle ? _google : null),
        const SizedBox(height: 8),
        TextButton(
          onPressed: idle ? _forgot : null,
          child: Text(context.t('m1.login.forgot')),
        ),
        TextButton(
          onPressed: idle ? _register : null,
          child: Text(context.t('m1.login.register')),
        ),
      ],
    );
  }

  Widget _secondFactor(BuildContext context) => AuthScaffold(
    title: context.t('m1.totp.title'),
    children: [
      Text(context.t('m1.login.totpIntro')),
      const SizedBox(height: 16),
      Form(
        key: codeForm,
        // Clavier texte : un code de secours contient des lettres (ABCD-EF23).
        child: TextFormField(
          key: const Key('second-factor-code'),
          controller: code,
          autofocus: true,
          readOnly: controller.busy,
          textDirection: TextDirection.ltr,
          textCapitalization: TextCapitalization.characters,
          autocorrect: false,
          enableSuggestions: false,
          autofillHints: const [AutofillHints.oneTimeCode],
          maxLength: 20,
          decoration: InputDecoration(
            label: FittedLabel(context.t('m1.login.totpCode')),
            errorMaxLines: 3,
          ),
          validator: (v) =>
              requiredField(context)(v) ??
              (_secondFactorFormat.hasMatch(v!.replaceAll(RegExp(r'\s'), ''))
                  ? null
                  : context.t('m1.login.codeFormat')),
          onFieldSubmitted: (_) => verify(),
        ),
      ),
      AuthSubmit(
        controller: controller,
        label: context.t('m1.login.verify'),
        onPressed: verify,
      ),
      const SizedBox(height: 8),
      TextButton(
        onPressed: controller.busy ? null : controller.restart,
        child: Text(context.t('m1.totp.backToLogin')),
      ),
    ],
  );
}
