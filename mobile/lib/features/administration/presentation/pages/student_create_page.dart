import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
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
      category = TextEditingController(text: 'B'),
      password = TextEditingController();
  String? referentId;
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
    for (final c in [firstName, lastName, email, phone, category, password]) {
      c.dispose();
    }
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    String? orNull(TextEditingController c) => c.text.trim().isEmpty ? null : c.text.trim();
    final created = await controller!.submit(NewStudent(
      firstName: firstName.text.trim(),
      lastName: lastName.text.trim(),
      email: orNull(email),
      phone: orNull(phone),
      licenseCategory: category.text.trim().toUpperCase(),
      initialPassword: password.text,
      referentInstructorId: referentId,
    ));
    if (created == null || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text('${created.fullName} est inscrit(e) : compte actif.')),
    );
    Navigator.pushReplacementNamed(context, '/admin/students/${created.id}');
  }

  @override
  Widget build(BuildContext context) {
    final c = controller!;
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) {
        InputDecoration field(String label, String apiField, {String? helper, Widget? suffix}) => InputDecoration(
              labelText: label,
              helperText: helper,
              errorText: c.fieldErrors[apiField],
              errorMaxLines: 3,
              suffixIcon: suffix,
            );
        String? required(String? v) => (v ?? '').trim().isEmpty ? 'Champ obligatoire.' : null;
        return Form(
          key: form,
          child: ListView(
            padding: const EdgeInsets.all(20),
            children: [
              Text('Inscription au guichet', style: Theme.of(context).textTheme.headlineSmall),
              const SizedBox(height: 8),
              const Text('Email ou téléphone obligatoire. Le compte est actif dès l’enregistrement.'),
              const SizedBox(height: 16),
              TextFormField(
                controller: firstName,
                readOnly: c.busy,
                textCapitalization: TextCapitalization.words,
                decoration: field('Prénom', 'firstName'),
                validator: required,
                maxLength: 80,
              ),
              TextFormField(
                controller: lastName,
                readOnly: c.busy,
                textCapitalization: TextCapitalization.words,
                decoration: field('Nom', 'lastName'),
                validator: required,
                maxLength: 80,
              ),
              TextFormField(
                controller: email,
                readOnly: c.busy,
                keyboardType: TextInputType.emailAddress,
                decoration: field('Email', 'email'),
                validator: (v) => (v ?? '').trim().isNotEmpty && !RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$').hasMatch(v!.trim())
                    ? 'Adresse email invalide.'
                    : null,
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: phone,
                readOnly: c.busy,
                keyboardType: TextInputType.phone,
                decoration: field('Téléphone', 'phone'),
              ),
              const SizedBox(height: 12),
              TextFormField(
                controller: category,
                readOnly: c.busy,
                textCapitalization: TextCapitalization.characters,
                decoration: field('Catégorie de permis', 'licenseCategory'),
                validator: required,
                maxLength: 5,
              ),
              FutureBuilder<List<StaffMember>>(
                future: instructors,
                builder: (context, snapshot) => DropdownButtonFormField<String?>(
                  initialValue: referentId,
                  decoration: field(
                    'Moniteur référent (facultatif)',
                    'referentInstructorId',
                    helper: snapshot.hasError ? 'Liste des moniteurs indisponible : à choisir plus tard.' : null,
                  ),
                  items: [
                    const DropdownMenuItem<String?>(value: null, child: Text('Aucun pour l’instant')),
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
                  'Mot de passe initial',
                  'initialPassword',
                  helper: '8 caractères minimum, une majuscule, un chiffre et un caractère spécial.',
                  suffix: IconButton(
                    tooltip: showPassword ? 'Masquer' : 'Afficher',
                    icon: Icon(showPassword ? Icons.visibility_off : Icons.visibility),
                    onPressed: () => setState(() => showPassword = !showPassword),
                  ),
                ),
                validator: required,
              ),
              if (c.error != null)
                Padding(
                  padding: const EdgeInsets.only(top: 16),
                  child: Text(c.error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                ),
              const SizedBox(height: 24),
              FilledButton.icon(
                onPressed: c.busy ? null : submit,
                icon: c.busy
                    ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                    : const Icon(Icons.person_add_alt_1),
                label: const Text('Inscrire l’élève'),
              ),
            ],
          ),
        );
      },
    );
  }
}
