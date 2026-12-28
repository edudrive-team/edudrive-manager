import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/auth_form_controller.dart';
import '../widgets/auth_form.dart';
import 'reset_password_page.dart';

/// Mot de passe oublié, étape 1 : demander un code. Le serveur ne dit jamais si le compte existe.
///
/// Se ferme avec `true` si le mot de passe a été changé à l'étape 2.
class ForgotPasswordPage extends StatefulWidget {
  const ForgotPasswordPage({super.key, required this.resetPassword, this.identifier = ''});

  final ResetPassword resetPassword;
  final String identifier;

  @override
  State<ForgotPasswordPage> createState() => _ForgotPasswordPageState();
}

class _ForgotPasswordPageState extends State<ForgotPasswordPage> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  late final identifier = TextEditingController(text: widget.identifier);

  @override
  void dispose() {
    controller.dispose();
    identifier.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final sent = await controller.run(() => widget.resetPassword.request(identifier.text));
    if (!sent || !mounted) return;
    final changed = await Navigator.push<bool>(
      context,
      MaterialPageRoute(
        builder: (_) => ResetPasswordPage(resetPassword: widget.resetPassword, identifier: identifier.text.trim()),
      ),
    );
    if (changed == true && mounted) Navigator.pop(context, true);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => AuthScaffold(
          title: context.t('m1.forgot.title'),
          children: [
            Text(context.t('m1.forgot.intro')),
            const SizedBox(height: 16),
            Form(key: form, child: IdentifierField(controller: identifier, enabled: !controller.busy)),
            AuthSubmit(controller: controller, label: context.t('m1.forgot.submit'), onPressed: submit),
          ],
        ),
      );
}
