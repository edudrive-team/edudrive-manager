import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/entities/person_rules.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/auth_form_controller.dart';
import '../widgets/auth_form.dart';

/// Activation du compte d'un élève avec le code reçu, et renvoi du code.
///
/// Le serveur exige aussi le mot de passe : après l'inscription ou une connexion refusée, il est
/// déjà rempli. Le compte activé, la session est ouverte et `AuthRepository.sessionChanges` prévient
/// l'application.
class ActivationPage extends StatefulWidget {
  const ActivationPage({
    super.key,
    required this.activateAccount,
    this.identifier = '',
    this.password = '',
    this.codeSent = false,
  });

  final ActivateAccount activateAccount;
  final String identifier;
  final String password;

  /// Un code vient d'être demandé (inscription) : le renvoi attend une minute.
  final bool codeSent;

  @override
  State<ActivationPage> createState() => _ActivationPageState();
}

class _ActivationPageState extends State<ActivationPage> {
  final controller = AuthFormController();
  final cooldown = CodeCooldown();
  final form = GlobalKey<FormState>();
  late final identifier = TextEditingController(text: widget.identifier),
      password = TextEditingController(text: widget.password);
  final code = TextEditingController();

  @override
  void initState() {
    super.initState();
    if (widget.codeSent) cooldown.start();
  }

  @override
  void dispose() {
    controller.dispose();
    cooldown.dispose();
    for (final c in [identifier, password, code]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final done = await controller.run(
      () => widget.activateAccount(identifier: identifier.text, code: code.text, password: password.text),
    );
    // Session ouverte : l'application prend le relais, cet écran n'a plus lieu d'être.
    if (done && mounted) await Navigator.maybePop(context);
  }

  Future<void> resend() async {
    if (normalizeEmail(identifier.text) == null && normalizeMoroccanPhone(identifier.text) == null) {
      form.currentState!.validate();
      return;
    }
    final sent = await controller.run(() => widget.activateAccount.resendCode(identifier.text));
    if (!sent || !mounted) return;
    cooldown.start();
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t('m1.auth.codeRequested'))));
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => AuthScaffold(
          title: context.t('m1.activation.title'),
          children: [
            Text(context.t(widget.codeSent ? 'm1.activation.sent' : 'm1.activation.intro')),
            const SizedBox(height: 16),
            Form(
              key: form,
              child: Column(
                children: [
                  IdentifierField(controller: identifier, enabled: !controller.busy),
                  const SizedBox(height: 12),
                  PasswordField(
                    controller: password,
                    enabled: !controller.busy,
                    label: context.t('m1.auth.password'),
                  ),
                  const SizedBox(height: 12),
                  OneTimeCodeField(controller: code, enabled: !controller.busy, onSubmitted: submit),
                ],
              ),
            ),
            AuthSubmit(controller: controller, label: context.t('m1.activation.submit'), onPressed: submit),
            const SizedBox(height: 8),
            ResendCodeButton(cooldown: cooldown, enabled: !controller.busy, onPressed: resend),
          ],
        ),
      );
}
