import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../domain/entities/accounts.dart';
import '../state/student_registration_controller.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Secrétariat et admin : inscription d'un élève au guichet. Le compte est actif tout de suite ;
/// l'élève se connecte avec le mot de passe initial remis au guichet.
class StudentCreatePage extends StatefulWidget {
  const StudentCreatePage({super.key});

  @override
  State<StudentCreatePage> createState() => _StudentCreatePageState();
}

class _StudentCreatePageState extends State<StudentCreatePage> {
  StudentRegistrationController? controller;
  final form = GlobalKey<FormState>();
  final firstName = TextEditingController(),
      lastName = TextEditingController(),
      email = TextEditingController(),
      phone = TextEditingController(),
      password = TextEditingController();
  String? referentId, category;
  bool showPassword = false;
  Future<List<StaffMember>>? instructors;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (controller != null) return;
    final d = M1Scope.of(context);
    controller = StudentRegistrationController(d.registerStudent);
    instructors = d
        .searchStaff(role: UserRole.instructor, size: 100)
        .then((p) => p.items.where((m) => m.accountStatus == AccountStatus.active).toList());
  }

  @override
  void dispose() {
    controller?.dispose();
    for (final c in [firstName, lastName, email, phone, password]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate() || category == null) return;
    String? orNull(TextEditingController c) => c.text.trim().isEmpty ? null : c.text.trim();
    final created = await controller!.submit(NewStudent(
      firstName: firstName.text.trim(),
      lastName: lastName.text.trim(),
      email: orNull(email),
      phone: orNull(phone),
      licenseCategory: category!,
      initialPassword: password.text,
      referentInstructorId: referentId,
    ));
    if (created == null || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(context.t('m1.create.done', {'name': created.fullName}))),
    );
    Navigator.pushReplacementNamed(context, '/admin/students/${created.id}');
  }

  @override
  Widget build(BuildContext context) {
    final c = controller!;
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) {
        String tr(String v) => StudentRegistrationController.isTranslationKey(v) ? context.t(v) : v;
        String? refusal(String apiField) => c.fieldErrors[apiField] == null ? null : tr(c.fieldErrors[apiField]!);
        InputDecoration field(String labelKey, String apiField, {String? helper, Widget? suffix}) => InputDecoration(
              label: FittedLabel(context.t(labelKey)),
              helperMaxLines: 6,
              helperText: helper,
              errorText: refusal(apiField),
              errorMaxLines: 3,
              suffixIcon: suffix,
            );
        return Form(
          key: form,
          // Pas de ListView : Form.validate ignorerait les champs sortis de l'écran.
          child: SingleChildScrollView(
            padding: const EdgeInsets.all(20),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                Text(context.t('m1.create.title'), style: Theme.of(context).textTheme.headlineSmall),
                const SizedBox(height: 8),
                Text(context.t('m1.create.intro')),
                const SizedBox(height: 16),
                NameField(
                  controller: firstName,
                  label: context.t('m1.create.firstName'),
                  enabled: !c.busy,
                  errorText: refusal('firstName'),
                ),
                NameField(
                  controller: lastName,
                  label: context.t('m1.create.lastName'),
                  enabled: !c.busy,
                  errorText: refusal('lastName'),
                ),
                EmailField(controller: email, enabled: !c.busy, errorText: refusal('email')),
                const SizedBox(height: 12),
                PhoneField(controller: phone, enabled: !c.busy, errorText: refusal('phone')),
                const SizedBox(height: 12),
                LicenseCategoryField(
                  fieldKey: const Key('student-category'),
                  load: M1Scope.of(context).offeredCategories.call,
                  value: category,
                  decoration: field('m1.create.category', 'licenseCategory'),
                  onChanged: c.busy
                      ? null
                      : (v) => setState(() {
                            category = v;
                            referentId = null; // un référent enseigne la catégorie de l'élève
                          }),
                ),
                const SizedBox(height: 12),
                FutureBuilder<List<StaffMember>>(
                  future: instructors,
                  builder: (context, snapshot) => DropdownButtonFormField<String?>(
                    isExpanded: true,
                    key: ValueKey('referent-$category'),
                    initialValue: referentId,
                    decoration: field(
                      'm1.create.referent',
                      'referentInstructorId',
                      helper: snapshot.hasError ? context.t('m1.create.referentUnavailable') : null,
                    ),
                    items: [
                      DropdownMenuItem<String?>(value: null, child: FittedLabel(context.t('m1.create.noReferent'))),
                      for (final m in snapshot.data ?? const <StaffMember>[])
                        if (m.categories.contains(category))
                          DropdownMenuItem<String?>(value: m.id, child: FittedLabel(m.fullName)),
                    ],
                    onChanged: c.busy ? null : (v) => setState(() => referentId = v),
                  ),
                ),
                const SizedBox(height: 12),
                TextFormField(
                  controller: password,
                  readOnly: c.busy,
                  obscureText: !showPassword,
                  autocorrect: false,
                  enableSuggestions: false,
                  decoration: field(
                    'm1.create.password',
                    'initialPassword',
                    helper: context.t('m1.create.passwordHint'),
                    suffix: IconButton(
                      tooltip: context.t(showPassword ? 'm1.create.hide' : 'm1.create.show'),
                      icon: Icon(showPassword ? Icons.visibility_off : Icons.visibility),
                      onPressed: () => setState(() => showPassword = !showPassword),
                    ),
                  ),
                  validator: newPasswordValidator(context),
                ),
                if (c.error != null)
                  Padding(
                    padding: const EdgeInsets.only(top: 16),
                    child: Text(tr(c.error!), style: TextStyle(color: Theme.of(context).colorScheme.error)),
                  ),
                const SizedBox(height: 24),
                FilledButton.icon(
                  onPressed: c.busy ? null : submit,
                  icon: c.busy
                      ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                      : const Icon(Icons.person_add_alt_1),
                  label: Text(context.t('m1.create.submit')),
                ),
              ],
            ),
          ),
        );
      },
    );
  }
}
