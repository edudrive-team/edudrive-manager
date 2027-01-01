import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../widgets/account_fields.dart';

/// Secrétariat et admin : nom, contact et catégorie d'un élève (§3.3.1).
///
/// Se ferme avec `true` après l'enregistrement : la fiche se recharge.
class StudentEditPage extends StatelessWidget {
  const StudentEditPage({super.key, required this.studentId});
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context);
    return M1AsyncView<StudentAccount>(
      identity: studentId,
      load: () => d.getStudent(studentId),
      builder: (context, student, reload) =>
          _StudentForm(key: ValueKey(student.version), student: student, reload: reload),
    );
  }
}

class _StudentForm extends StatefulWidget {
  const _StudentForm({super.key, required this.student, required this.reload});
  final StudentAccount student;
  final Future<void> Function() reload;

  @override
  State<_StudentForm> createState() => _StudentFormState();
}

class _StudentFormState extends State<_StudentForm> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  late final firstName = TextEditingController(text: widget.student.firstName),
      lastName = TextEditingController(text: widget.student.lastName),
      email = TextEditingController(text: widget.student.email),
      phone = TextEditingController(text: widget.student.phone);
  late String category = widget.student.licenseCategory;

  @override
  void dispose() {
    controller.dispose();
    for (final c in [firstName, lastName, email, phone]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final update = M1Scope.of(context).updateStudent;
    final ok = await controller.run(() => update(
          widget.student,
          StudentChanges(
            firstName: firstName.text.trim(),
            lastName: lastName.text.trim(),
            email: textOrNull(email),
            phone: textOrNull(phone),
            licenseCategory: category,
            studentStatus: widget.student.studentStatus,
          ),
        ));
    if (!ok || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t('m1.saved'))));
    Navigator.pop(context, true);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final idle = !controller.busy, saved = widget.student;
          return Form(
            key: form,
            // Pas de ListView : Form.validate ignorerait les champs sortis de l'écran.
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  NameField(
                    name: PersonName.first,
                    controller: firstName,
                    enabled: idle,
                    errorText: PersonName.first.refusal(context, controller.failure),
                  ),
                  NameField(
                    name: PersonName.last,
                    controller: lastName,
                    enabled: idle,
                    errorText: PersonName.last.refusal(context, controller.failure),
                  ),
                  EmailField(controller: email, enabled: idle, saved: saved.email),
                  const SizedBox(height: 12),
                  PhoneField(controller: phone, enabled: idle, saved: saved.phone),
                  const ContactChangeHint(),
                  const SizedBox(height: 12),
                  LicenseCategoryField(
                    fieldKey: const Key('student-category'),
                    load: M1Scope.of(context).offeredCategories.call,
                    value: category,
                    decoration: InputDecoration(label: FittedLabel(context.t('m1.create.category'))),
                    onChanged: idle ? (v) => setState(() => category = v!) : null,
                  ),
                  AuthSubmit(controller: controller, label: context.t('m1.save'), onPressed: submit),
                  if (controller.failure?.code == 'STALE_VERSION')
                    TextButton(onPressed: widget.reload, child: Text(context.t('m1.reload'))),
                ],
              ),
            ),
          );
        },
      );
}
