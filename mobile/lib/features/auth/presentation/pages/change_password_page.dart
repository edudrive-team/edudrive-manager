import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../state/auth_form_controller.dart';
import '../widgets/auth_form.dart';
import '../widgets/password_rules.dart';

/// Tous les rôles : changement de mot de passe (§3.1.1).
///
/// Le serveur ferme toutes les sessions, celle-ci comprise : l'application revient donc à la
/// connexion. L'écran le dit avant l'envoi.
class ChangePasswordPage extends StatefulWidget {
  const ChangePasswordPage({super.key});

  @override
  State<ChangePasswordPage> createState() => _ChangePasswordPageState();
}

class _ChangePasswordPageState extends State<ChangePasswordPage> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  final current = TextEditingController(), password = TextEditingController(), confirmation = TextEditingController();

  @override
  void dispose() {
    controller.dispose();
    for (final c in [current, password, confirmation]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    // Lus avant l'appel : cet écran disparaît avec la session.
    final change = M1Scope.of(context).changePassword, messenger = ScaffoldMessenger.of(context);
    final done = context.t('m1.reset.done');
    final ok = await controller.run(() => change(currentPassword: current.text, newPassword: password.text));
    if (ok) messenger.showSnackBar(SnackBar(content: Text(done)));
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final idle = !controller.busy;
          return Form(
            key: form,
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: AutofillGroup(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    Text(context.t('m1.changePassword.sessions')),
                    const SizedBox(height: 16),
                    PasswordField(
                      controller: current,
                      enabled: idle,
                      label: context.t('m1.changePassword.current'),
                    ),
                    const SizedBox(height: 12),
                    PasswordField(
                      controller: password,
                      enabled: idle,
                      label: context.t('m1.reset.newPassword'),
                      isNew: true,
                    ),
                    const SizedBox(height: 6),
                    PasswordRules(password: password),
                    const SizedBox(height: 12),
                    PasswordField(
                      controller: confirmation,
                      enabled: idle,
                      label: context.t('m1.changePassword.confirm'),
                      isNew: true,
                      validator: (v) => v == password.text ? null : context.t('m1.changePassword.mismatch'),
                      onSubmitted: submit,
                    ),
                    AuthSubmit(controller: controller, label: context.t('m1.reset.submit'), onPressed: submit),
                  ],
                ),
              ),
            ),
          );
        },
      );
}
