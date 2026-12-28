import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/auth_form_controller.dart';
import '../widgets/auth_form.dart';
import '../widgets/password_rules.dart';

/// Mot de passe oublié, étape 2 : code reçu et nouveau mot de passe.
///
/// Se ferme avec `true` une fois le mot de passe changé. Le serveur ferme alors toutes les
/// sessions : il faut se reconnecter.
class ResetPasswordPage extends StatefulWidget {
  const ResetPasswordPage({super.key, required this.resetPassword, required this.identifier});

  final ResetPassword resetPassword;

  /// Contact auquel le code vient d'être demandé.
  final String identifier;

  @override
  State<ResetPasswordPage> createState() => _ResetPasswordPageState();
}

class _ResetPasswordPageState extends State<ResetPasswordPage> {
  final controller = AuthFormController();
  final cooldown = CodeCooldown();
  final form = GlobalKey<FormState>();
  final code = TextEditingController(), password = TextEditingController();

  @override
  void initState() {
    super.initState();
    cooldown.start();
  }

  @override
  void dispose() {
    controller.dispose();
    cooldown.dispose();
    code.dispose();
    password.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final done = await controller.run(() => widget.resetPassword
        .confirm(identifier: widget.identifier, code: code.text, newPassword: password.text));
    if (done && mounted) Navigator.pop(context, true);
  }

  Future<void> resend() async {
    final sent = await controller.run(() => widget.resetPassword.request(widget.identifier));
    if (!sent || !mounted) return;
    cooldown.start();
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t('m1.auth.codeRequested'))));
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => AuthScaffold(
          title: context.t('m1.reset.title'),
          children: [
            Text(context.t('m1.reset.intro')),
            const SizedBox(height: 8),
            Text(widget.identifier, textDirection: TextDirection.ltr, style: Theme.of(context).textTheme.titleMedium),
            const SizedBox(height: 16),
            Form(
              key: form,
              child: Column(
                children: [
                  OneTimeCodeField(controller: code, enabled: !controller.busy),
                  const SizedBox(height: 12),
                  PasswordField(
                    controller: password,
                    enabled: !controller.busy,
                    label: context.t('m1.reset.newPassword'),
                    isNew: true,
                    onSubmitted: submit,
                  ),
                  const SizedBox(height: 6),
                  PasswordRules(password: password),
                ],
              ),
            ),
            AuthSubmit(controller: controller, label: context.t('m1.reset.submit'), onPressed: submit),
            const SizedBox(height: 8),
            ResendCodeButton(cooldown: cooldown, enabled: !controller.busy, onPressed: resend),
          ],
        ),
      );
}
