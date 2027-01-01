import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/theme/app_theme.dart';
import '../../domain/entities/failure.dart';
import '../../domain/usecases/auth_usecases.dart' show brokenPasswordRules;
import '../state/auth_form_controller.dart';
import 'm1_widgets.dart';
import 'person_fields.dart';

export 'person_fields.dart';

/// Briques des écrans de connexion, d'inscription, d'activation et de mot de passe oublié.

/// Message d'un refus de l'authentification, dans la langue de l'écran.
///
/// À la différence de [failureMessage], un 401 veut dire ici « identifiants ou code refusés »,
/// pas « session expirée », et un 403 décrit l'état du compte.
String authFailureMessage(BuildContext context, DomainFailure failure) {
  final key = switch (failure.code) {
    'INVALID_CREDENTIALS' => 'm1.auth.error.credentials',
    'ACCOUNT_NOT_ACTIVATED' => 'm1.auth.error.notActivated',
    'ACCOUNT_LOCKED' => 'm1.auth.error.locked',
    'ACCOUNT_DISABLED' => 'm1.auth.error.disabled',
    'TEMPORARILY_LOCKED' => 'm1.auth.error.tooManyAttempts',
    'INVALID_TOTP_CODE' => 'm1.auth.error.wrongCode',
    'INVALID_MFA_CHALLENGE' || 'TOTP_REQUIRED' => 'm1.auth.error.stepExpired',
    'INVALID_CODE' => 'm1.auth.error.invalidCode',
    'INVALID_IDENTIFIER' => 'm1.auth.error.invalidIdentifier',
    'UNKNOWN_CATEGORY' => 'm1.auth.error.unknownCategory',
    'CODE_DELIVERY_UNAVAILABLE' => 'm1.auth.error.deliveryUnavailable',
    'INVALID_OAUTH_TOKEN' => 'm1.google.error.refused',
    'OAUTH_EMAIL_NOT_VERIFIED' => 'm1.google.error.emailNotVerified',
    'OAUTH_ACCOUNT_MISMATCH' => 'm1.google.error.mismatch',
    'OAUTH_NOT_CONFIGURED' ||
    'OAUTH_UNAVAILABLE' => 'm1.google.error.unavailable',
    'GOOGLE_SIGN_IN_FAILED' => 'm1.google.error.failed',
    'UNEXPECTED' => 'm1.error.unexpected',
    _ => null,
  };
  if (key != null) return context.t(key);
  // Un code connu est traduit ; le détail par champ, lui, reste dans la langue du serveur.
  if (failureKey(failure) == null && failure.fields.isNotEmpty) {
    return failure.fields.values.toSet().join('\n');
  }
  return failureMessage(context, failure);
}

/// Page centrée et défilante, comme l'activation TOTP.
class AuthScaffold extends StatelessWidget {
  const AuthScaffold({
    super.key,
    required this.title,
    required this.children,
    this.actions = const [],
    this.brandHero = false,
  });

  final String title;
  final List<Widget> actions, children;
  final bool brandHero;

  @override
  Widget build(BuildContext context) {
    final showPhoto =
        brandHero &&
        MediaQuery.sizeOf(context).height >= 640 &&
        MediaQuery.viewInsetsOf(context).bottom == 0;
    return AppScaffold(
      title: const AppBrand(),
      actions: actions,
      body: SingleChildScrollView(
        keyboardDismissBehavior: ScrollViewKeyboardDismissBehavior.onDrag,
        padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 16),
        child: Center(
          child: ConstrainedBox(
            constraints: const BoxConstraints(maxWidth: 460),
            child: AutofillGroup(
              child: AppCard(
                padding: EdgeInsets.zero,
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    if (showPhoto)
                      AspectRatio(
                        aspectRatio: 3.1,
                        child: Image.asset(
                          'assets/edudrive-sign-in.png',
                          fit: BoxFit.cover,
                          excludeFromSemantics: true,
                        ),
                      ),
                    Padding(
                      padding: const EdgeInsets.all(EduSpace.page),
                      child: Column(
                        crossAxisAlignment: CrossAxisAlignment.stretch,
                        children: [
                          Semantics(
                            header: true,
                            child: Text(
                              title,
                              style: Theme.of(context).textTheme.headlineMedium,
                            ),
                          ),
                          if (brandHero) ...[
                            const SizedBox(height: 6),
                            Text(context.t('ux.signInIntro')),
                          ],
                          const SizedBox(height: 16),
                          ...children,
                        ],
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}

String? Function(String?) requiredField(BuildContext context) =>
    (value) =>
        (value ?? '').trim().isEmpty ? context.t('m1.create.required') : null;

String? Function(String?) newPasswordValidator(BuildContext context) =>
    (value) {
      if ((value ?? '').isEmpty) return context.t('m1.create.required');
      return brokenPasswordRules(value!).isEmpty
          ? null
          : context.t('m1.error.weakPassword');
    };

class PasswordField extends StatefulWidget {
  const PasswordField({
    super.key,
    required this.controller,
    required this.enabled,
    required this.label,
    this.isNew = false,
    this.validator,
    this.onSubmitted,
  });

  final TextEditingController controller;
  final bool enabled;
  final String label;

  /// Nouveau mot de passe : le gestionnaire du téléphone propose d'en créer un.
  final bool isNew;

  /// Remplace le contrôle habituel (confirmation du mot de passe).
  final FormFieldValidator<String>? validator;
  final VoidCallback? onSubmitted;

  @override
  State<PasswordField> createState() => _PasswordFieldState();
}

class _PasswordFieldState extends State<PasswordField> {
  bool visible = false;

  @override
  Widget build(BuildContext context) => TextFormField(
    controller: widget.controller,
    readOnly: !widget.enabled,
    obscureText: !visible,
    textDirection: TextDirection.ltr,
    autocorrect: false,
    enableSuggestions: false,
    autofillHints: [
      widget.isNew ? AutofillHints.newPassword : AutofillHints.password,
    ],
    decoration: InputDecoration(
      label: FittedLabel(widget.label),
      errorMaxLines: 3,
      suffixIcon: IconButton(
        tooltip: context.t(visible ? 'm1.create.hide' : 'm1.create.show'),
        icon: Icon(visible ? Icons.visibility_off : Icons.visibility),
        onPressed: () => setState(() => visible = !visible),
      ),
    ),
    validator:
        widget.validator ??
        (widget.isNew
            ? newPasswordValidator(context)
            // Pas de trim : une espace fait partie du mot de passe.
            : (value) => (value ?? '').isEmpty
                  ? context.t('m1.create.required')
                  : null),
    onFieldSubmitted: widget.onSubmitted == null
        ? null
        : (_) => widget.onSubmitted!(),
  );
}

/// Code à 6 chiffres reçu par email ou SMS.
class OneTimeCodeField extends StatelessWidget {
  const OneTimeCodeField({
    super.key,
    required this.controller,
    required this.enabled,
    this.onSubmitted,
  });

  final TextEditingController controller;
  final bool enabled;
  final VoidCallback? onSubmitted;

  @override
  Widget build(BuildContext context) => TextFormField(
    controller: controller,
    readOnly: !enabled,
    textDirection: TextDirection.ltr,
    keyboardType: TextInputType.number,
    autofillHints: const [AutofillHints.oneTimeCode],
    inputFormatters: [
      FilteringTextInputFormatter.digitsOnly,
      LengthLimitingTextInputFormatter(6),
    ],
    decoration: InputDecoration(
      label: FittedLabel(context.t('m1.totp.codeLabel')),
    ),
    validator: (value) =>
        (value ?? '').length == 6 ? null : context.t('m1.error.totpFormat'),
    onFieldSubmitted: onSubmitted == null ? null : (_) => onSubmitted!(),
  );
}

/// Refus en cours (lu par les lecteurs d'écran), puis bouton d'envoi.
///
/// Un nom ou prénom refusé n'est pas répété ici : [NameField] l'affiche sous le champ.
class AuthSubmit extends StatelessWidget {
  const AuthSubmit({
    super.key,
    required this.controller,
    required this.label,
    required this.onPressed,
    this.enabled = true,
  });

  final AuthFormController controller;
  final String label;
  final VoidCallback onPressed;
  final bool enabled;

  bool _underField(BuildContext context) =>
      PersonName.values.any((name) => name.refusal(context, controller.failure) != null);

  @override
  Widget build(BuildContext context) => Column(
    crossAxisAlignment: CrossAxisAlignment.stretch,
    children: [
      if (controller.failure != null && !_underField(context))
        Padding(
          padding: const EdgeInsets.only(top: 16),
          child: Semantics(
            liveRegion: true,
            child: Text(
              authFailureMessage(context, controller.failure!),
              key: const Key('auth-error'),
              style: TextStyle(color: Theme.of(context).colorScheme.error),
            ),
          ),
        ),
      const SizedBox(height: 24),
      FilledButton(
        key: const Key('auth-submit'),
        onPressed: controller.busy || !enabled ? null : onPressed,
        child: controller.busy
            ? const SizedBox.square(
                dimension: 20,
                child: CircularProgressIndicator(strokeWidth: 2),
              )
            : Text(label),
      ),
    ],
  );
}

/// « Renvoyer le code », inactif pendant l'attente imposée par le serveur.
class ResendCodeButton extends StatelessWidget {
  const ResendCodeButton({
    super.key,
    required this.cooldown,
    required this.enabled,
    required this.onPressed,
  });

  final CodeCooldown cooldown;
  final bool enabled;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => ListenableBuilder(
    listenable: cooldown,
    builder: (context, _) => TextButton(
      key: const Key('auth-resend'),
      onPressed: enabled && !cooldown.active ? onPressed : null,
      child: Text(
        cooldown.active
            ? context.t('m1.auth.resendIn', {'value': '${cooldown.remaining}'})
            : context.t('m1.auth.resend'),
      ),
    ),
  );
}
