import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/usecases/auth_usecases.dart';
import '../state/auth_form_controller.dart';
import '../widgets/auth_form.dart';
import '../widgets/license_category_field.dart';
import '../widgets/password_rules.dart';
import 'activation_page.dart';

/// Inscription en ligne d'un élève, suivie de l'activation par code.
///
/// Le serveur répond de la même façon si le contact a déjà un compte : l'écran d'activation reste
/// donc neutre (« si ce contact n'a pas déjà un compte... »).
class RegisterPage extends StatefulWidget {
  const RegisterPage({
    super.key,
    required this.registerStudent,
    required this.activateAccount,
    required this.offeredCategories,
  });

  final RegisterStudent registerStudent;
  final ActivateAccount activateAccount;
  final GetOfferedCategories offeredCategories;

  @override
  State<RegisterPage> createState() => _RegisterPageState();
}

class _RegisterPageState extends State<RegisterPage> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  final firstName = TextEditingController(),
      lastName = TextEditingController(),
      identifier = TextEditingController(),
      password = TextEditingController();
  String? category;

  @override
  void dispose() {
    controller.dispose();
    for (final c in [firstName, lastName, identifier, password]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate() || category == null) return;
    final done = await controller.run(() => widget.registerStudent(
          identifier: identifier.text,
          password: password.text,
          firstName: firstName.text,
          lastName: lastName.text,
          licenseCategory: category!,
        ));
    if (!done || !mounted) return;
    await Navigator.pushReplacement(
      context,
      MaterialPageRoute<void>(
        builder: (_) => ActivationPage(
          activateAccount: widget.activateAccount,
          identifier: identifier.text.trim(),
          password: password.text,
          codeSent: true,
        ),
      ),
    );
  }

  Widget _text(TextEditingController field, String label, String hint, TextCapitalization caps, int max) =>
      TextFormField(
        controller: field,
        readOnly: controller.busy,
        textCapitalization: caps,
        textInputAction: TextInputAction.next,
        autofillHints: [hint],
        maxLength: max,
        decoration: InputDecoration(labelText: context.t(label)),
        validator: requiredField(context),
      );

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => AuthScaffold(
          title: context.t('m1.register.title'),
          children: [
            Text(context.t('m1.register.intro')),
            const SizedBox(height: 16),
            Form(
              key: form,
              child: Column(
                children: [
                  _text(firstName, 'm1.create.firstName', AutofillHints.givenName, TextCapitalization.words, 100),
                  _text(lastName, 'm1.create.lastName', AutofillHints.familyName, TextCapitalization.words, 100),
                  IdentifierField(controller: identifier, enabled: !controller.busy),
                  const SizedBox(height: 12),
                  LicenseCategoryField(
                    fieldKey: const Key('register-category'),
                    load: widget.offeredCategories.call,
                    value: category,
                    decoration: InputDecoration(labelText: context.t('m1.create.category')),
                    onChanged: controller.busy ? null : (v) => setState(() => category = v),
                  ),
                  const SizedBox(height: 12),
                  PasswordField(
                    controller: password,
                    enabled: !controller.busy,
                    label: context.t('m1.auth.password'),
                    isNew: true,
                    onSubmitted: submit,
                  ),
                  const SizedBox(height: 6),
                  PasswordRules(password: password),
                ],
              ),
            ),
            AuthSubmit(controller: controller, label: context.t('m1.register.submit'), onPressed: submit),
          ],
        ),
      );
}
