import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../domain/entities/accounts.dart';
import '../state/student_registration_controller.dart';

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
        InputDecoration field(String labelKey, String apiField, {String? helper, Widget? suffix}) => InputDecoration(
              labelText: context.t(labelKey),
              helperText: helper,
              errorText: c.fieldErrors[apiField] == null ? null : tr(c.fieldErrors[apiField]!),
              errorMaxLines: 3,
              suffixIcon: suffix,
            );
        String? required(String? v) => (v ?? '').trim().isEmpty ? context.t('m1.create.required') : null;
        return Form(
          key: form,
          child: ListView(
            padding: const EdgeInsets.all(20),
            children: [
              Text(context.t('m1.create.title'), style: Theme.of(context).textTheme.headlineSmall),
              const SizedBox(height: 8),
              Text(context.t('m1.create.intro')),
              const SizedBox(height: 16),
              TextFormField(
                controller: firstName,
                readOnly: c.busy,
                textCapitalization: TextCapitalization.words,
                decoration: field('m1.create.firstName', 'firstName'),
                validator: required,
                maxLength: 80,
              ),
              TextFormField(
                controller: lastName,
                readOnly: c.busy,
                textCapitalization: TextCapitalization.words,
                decoration: field('m1.create.lastName', 'lastName'),
                validator: required,
                maxLength: 80,
              ),
              TextFormField(
                controller: email,
                readOnly: c.busy,
                keyboardType: TextInputType.emailAddress,
                decoration: field('m1.create.email', 'email'),
                validator: (v) => (v ?? '').trim().isNotEmpty && !RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(v!.trim())
                    ? context.t('m1.create.invalidEmail')
                    : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: phone,
                readOnly: c.busy,
                keyboardType: TextInputType.phone,
                decoration: field('m1.create.phone', 'phone'),
              ),
              const SizedBox(height: 12),
              LicenseCategoryField(
                fieldKey: const Key('student-category'),
                load: M1Scope.of(context).offeredCategories.call,
                value: category,
                decoration: field('m1.create.category', 'licenseCategory'),
                onChanged: c.busy ? null : (v) => setState(() => category = v),
              ),
              const SizedBox(height: 12),
              FutureBuilder<List<StaffMember>>(
                future: instructors,
                builder: (context, snapshot) => DropdownButtonFormField<String?>(
                  initialValue: referentId,
                  decoration: field(
                    'm1.create.referent',
                    'referentInstructorId',
                    helper: snapshot.hasError ? context.t('m1.create.referentUnavailable') : null,
                  ),
                  items: [
                    DropdownMenuItem<String?>(value: null, child: Text(context.t('m1.create.noReferent'))),
                    for (final m in snapshot.data ?? const <StaffMember>[])
                      DropdownMenuItem<String?>(value: m.id, child: Text(m.fullName)),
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
                validator: required,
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
        );
      },
    );
  }
}
