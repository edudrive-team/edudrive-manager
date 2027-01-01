import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/password_rules.dart';
import '../../domain/entities/accounts.dart';
import '../widgets/account_fields.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Administrateur : compte d'un moniteur, d'un secrétaire ou d'un administrateur, actif aussitôt.
class StaffCreatePage extends StatefulWidget {
  const StaffCreatePage({super.key});

  @override
  State<StaffCreatePage> createState() => _StaffCreatePageState();
}

class _StaffCreatePageState extends State<StaffCreatePage> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  final firstName = TextEditingController(),
      lastName = TextEditingController(),
      email = TextEditingController(),
      phone = TextEditingController(),
      password = TextEditingController();
  UserRole role = UserRole.instructor;
  Set<String> categories = {};

  @override
  void dispose() {
    controller.dispose();
    for (final c in [firstName, lastName, email, phone, password]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final staff = M1Scope.of(context).manageStaff;
    StaffMember? created;
    await controller.run(() async => created = await staff.create(NewStaffMember(
          role: role,
          firstName: firstName.text.trim(),
          lastName: lastName.text.trim(),
          email: textOrNull(email),
          phone: textOrNull(phone),
          initialPassword: password.text,
          categories: role == UserRole.instructor ? categories : const {},
        )));
    if (created == null || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(context.t('m1.staff.created', {'name': created!.fullName}))),
    );
    Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final idle = !controller.busy;
          return Form(
            key: form,
            // Pas de ListView : Form.validate ignorerait les champs sortis de l'écran.
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(context.t('m1.staff.intro')),
                  const SizedBox(height: 16),
                  DropdownButtonFormField<UserRole>(
                    key: const Key('staff-role'),
                    initialValue: role,
                    decoration: InputDecoration(label: FittedLabel(context.t('m1.staff.role'))),
                    items: [
                      for (final r in UserRole.values.where((r) => r.isStaff))
                        DropdownMenuItem(value: r, child: FittedLabel(roleLabel(context, r))),
                    ],
                    onChanged: idle ? (r) => setState(() => role = r!) : null,
                  ),
                  const SizedBox(height: 12),
                  NameField(controller: firstName, label: context.t('m1.create.firstName'), enabled: idle),
                  NameField(controller: lastName, label: context.t('m1.create.lastName'), enabled: idle),
                  EmailField(controller: email, enabled: idle),
                  const SizedBox(height: 12),
                  PhoneField(controller: phone, enabled: idle),
                  const SizedBox(height: 16),
                  if (role == UserRole.instructor) ...[
                    CategoryChips(
                      load: M1Scope.of(context).offeredCategories.call,
                      selected: categories,
                      onChanged: idle ? (v) => setState(() => categories = v) : null,
                    ),
                    const SizedBox(height: 12),
                  ],
                  PasswordField(
                    controller: password,
                    enabled: idle,
                    label: context.t('m1.create.password'),
                    isNew: true,
                  ),
                  const SizedBox(height: 6),
                  PasswordRules(password: password),
                  AuthSubmit(controller: controller, label: context.t('m1.staff.create'), onPressed: submit),
                ],
              ),
            ),
          );
        },
      );
}
