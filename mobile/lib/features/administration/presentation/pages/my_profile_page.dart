import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/failure.dart';
import '../../../auth/domain/entities/my_profile.dart';
import '../../../auth/domain/usecases/auth_usecases.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/state/biometric_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/biometric_widgets.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/documents.dart';
import '../../domain/repositories/document_files.dart';
import '../widgets/account_fields.dart';
import '../widgets/pending_contacts_card.dart';

/// Tous les rôles : photo, coordonnées, catégorie visée (élève), mot de passe et déverrouillage
/// biométrique.
class MyProfilePage extends StatelessWidget {
  const MyProfilePage({super.key});

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context);
    return M1AsyncView<MyProfile>(
      load: d.myProfile.call,
      builder: (context, profile, reload) => ListView(
        padding: const EdgeInsets.all(20),
        children: [
          _Photo(profile: profile, reload: reload),
          const SizedBox(height: 16),
          // Nouvelle version enregistrée : le formulaire repart des valeurs du serveur.
          _ProfileForm(key: ValueKey((profile.version, profile.student?.licenseCategoryLocked)), profile: profile, reload: reload),
          PendingContactsCard(contacts: profile.pending, verification: d.verifyMyContact, onChanged: reload),
          const Divider(height: 40),
          ListTile(
            contentPadding: EdgeInsets.zero,
            leading: const Icon(Icons.lock_outline),
            title: Text(context.t('m1.route.changePassword')),
            trailing: const Icon(Icons.chevron_right),
            onTap: () => Navigator.pushNamed(context, '/profile/password'),
          ),
          _BiometricOption(controller: d.biometrics),
        ],
      ),
    );
  }
}

class _Photo extends StatefulWidget {
  const _Photo({required this.profile, required this.reload});
  final MyProfile profile;
  final Future<void> Function() reload;

  @override
  State<_Photo> createState() => _PhotoState();
}

class _PhotoState extends State<_Photo> {
  Future<DownloadedFile?>? photo;
  bool busy = false;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    photo ??= _download();
  }

  /// Profil relu : l'adresse de la photo peut être la même alors que l'image a changé.
  @override
  void didUpdateWidget(_Photo old) {
    super.didUpdateWidget(old);
    if (!identical(old.profile, widget.profile)) photo = _download();
  }

  /// La photo est un confort : en cas d'échec, les initiales restent affichées.
  Future<DownloadedFile?> _download() async {
    if (widget.profile.photoPath == null) return null;
    try {
      return await M1Scope.of(context).profilePhoto.of(widget.profile.id);
    } on DomainFailure {
      return null;
    }
  }

  Future<void> _run(String done, Future<bool> Function(M1Dependencies d) action) async {
    final d = M1Scope.of(context), messenger = ScaffoldMessenger.of(context)..clearSnackBars();
    setState(() => busy = true);
    try {
      if (!await action(d)) return;
      await widget.reload();
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(context.t(done))));
    } catch (e) {
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(_message(e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  String _message(Object error) => switch (error) {
        DomainFailure(code: 'FILE_TOO_LARGE') => context.t('m1.profile.photoTooLarge'),
        DomainFailure(code: 'UNSUPPORTED_FILE_TYPE') => context.t('m1.profile.photoType'),
        _ => failureMessage(context, error),
      };

  Future<void> _pick(PickSource source) => _run('m1.profile.photoSaved', (d) async {
        final file = await d.picker.pick(source, portrait: true);
        if (file == null) return false;
        await d.profilePhoto.set(file);
        return true;
      });

  Future<void> _remove() => _run('m1.profile.photoRemoved', (d) async {
        await d.profilePhoto.remove();
        return true;
      });

  @override
  Widget build(BuildContext context) {
    final p = widget.profile;
    final initials = [p.firstName, p.lastName].where((n) => n.isNotEmpty).map((n) => n.characters.first).join();
    final description = context.t('m1.profile.photo');
    // Taille fixe : les initiales suivent le cercle, pas la taille du texte.
    final fallback = Text(
      initials.toUpperCase(),
      semanticsLabel: description,
      textScaler: TextScaler.noScaling,
      style: Theme.of(context).textTheme.headlineMedium,
    );
    return Column(
      children: [
        CircleAvatar(
          radius: 48,
          child: busy
              ? CircularProgressIndicator(semanticsLabel: context.t('m1.loading'))
              : FutureBuilder<DownloadedFile?>(
                  future: photo,
                  builder: (context, snapshot) => snapshot.data == null
                      ? fallback
                      : ClipOval(
                          child: Image.memory(
                            snapshot.data!.bytes,
                            key: const Key('profile-photo'),
                            semanticLabel: description,
                            width: 96,
                            height: 96,
                            fit: BoxFit.cover,
                            errorBuilder: (_, _, _) => fallback,
                          ),
                        ),
                ),
        ),
        const SizedBox(height: 8),
        Wrap(
          alignment: WrapAlignment.center,
          spacing: 8,
          children: [
            TextButton.icon(
              onPressed: busy ? null : () => _pick(PickSource.camera),
              icon: const Icon(Icons.photo_camera_outlined),
              label: Text(context.t('m1.profile.takePhoto')),
            ),
            TextButton.icon(
              onPressed: busy ? null : () => _pick(PickSource.gallery),
              icon: const Icon(Icons.photo_library_outlined),
              label: Text(context.t('m1.profile.pickPhoto')),
            ),
            if (p.photoPath != null)
              TextButton.icon(
                onPressed: busy ? null : _remove,
                icon: const Icon(Icons.delete_outline),
                label: Text(context.t('m1.profile.removePhoto')),
              ),
          ],
        ),
      ],
    );
  }
}

class _ProfileForm extends StatefulWidget {
  const _ProfileForm({super.key, required this.profile, required this.reload});
  final MyProfile profile;
  final Future<void> Function() reload;

  @override
  State<_ProfileForm> createState() => _ProfileFormState();
}

class _ProfileFormState extends State<_ProfileForm> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();
  late final firstName = TextEditingController(text: widget.profile.firstName),
      lastName = TextEditingController(text: widget.profile.lastName),
      email = TextEditingController(text: widget.profile.email),
      phone = TextEditingController(text: widget.profile.phone),
      password = TextEditingController();

  /// Sans aucun contact, l'envoi sera refusé : inutile de demander le mot de passe.
  bool get contactChanged =>
      (email.text.trim().isNotEmpty || phone.text.trim().isNotEmpty) &&
      UpdateMyProfile.changesContact(widget.profile, email: email.text, phone: phone.text);
  late String? category = widget.profile.student?.licenseCategory;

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
    final update = M1Scope.of(context).updateMyProfile, messenger = ScaffoldMessenger.of(context);
    final done = context.t('m1.saved');
    final saved = await controller.run(() => update(
          widget.profile,
          firstName: firstName.text,
          lastName: lastName.text,
          email: email.text,
          phone: phone.text,
          licenseCategory: category,
          currentPassword: password.text,
        ));
    if (!saved) return;
    messenger.showSnackBar(SnackBar(content: Text(done)));
    await widget.reload();
  }

  /// Un téléphone laissé ouvert ne doit pas suffire à détourner le compte.
  Widget _identityCheck(BuildContext context, bool idle) => Padding(
        key: const Key('identity-check'),
        padding: const EdgeInsets.only(top: 12),
        child: widget.profile.hasPassword
            ? Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(context.t('m1.identity.passwordHint')),
                  const SizedBox(height: 8),
                  PasswordField(
                    controller: password,
                    enabled: idle,
                    label: context.t('m1.changePassword.current'),
                    onSubmitted: submit,
                  ),
                ],
              )
            : Text(context.t('m1.identity.googleHint')),
      );

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final p = widget.profile, student = p.student, idle = !controller.busy;
          return Form(
            key: form,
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
                EmailField(controller: email, enabled: idle, saved: p.email),
                const SizedBox(height: 12),
                PhoneField(controller: phone, enabled: idle, saved: p.phone),
                const ContactChangeHint(),
                ListenableBuilder(
                  listenable: Listenable.merge([email, phone]),
                  builder: (context, _) => contactChanged ? _identityCheck(context, idle) : const SizedBox.shrink(),
                ),
                if (student != null) ...[
                  const SizedBox(height: 12),
                  LicenseCategoryField(
                    fieldKey: const Key('profile-category'),
                    load: student.licenseCategoryLocked ? () async => const [] : M1Scope.of(context).offeredCategories.call,
                    value: category,
                    decoration: InputDecoration(
                      label: FittedLabel(context.t('m1.profile.category')),
                      helperText: student.licenseCategoryLocked ? context.t('m1.profile.categoryLocked') : null,
                      helperMaxLines: 6,
                    ),
                    onChanged: student.licenseCategoryLocked || !idle ? null : (v) => setState(() => category = v),
                  ),
                ],
                AuthSubmit(controller: controller, label: context.t('m1.save'), onPressed: submit),
                if (const {'STALE_VERSION', 'LICENSE_CATEGORY_LOCKED'}.contains(controller.failure?.code))
                  TextButton(onPressed: widget.reload, child: Text(context.t('m1.reload'))),
              ],
            ),
          );
        },
      );
}

class _BiometricOption extends StatelessWidget {
  const _BiometricOption({required this.controller});
  final BiometricController controller;

  Future<void> _toggle(BuildContext context, bool on) async {
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars(), refused = context.t('m1.biometric.notEnabled');
    final done =
        on ? await controller.enable(biometricPrompt(context, 'm1.biometric.enableReason')) : await controller.disable();
    if (on && !done) messenger.showSnackBar(SnackBar(content: Text(refused)));
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => SwitchListTile(
          contentPadding: EdgeInsets.zero,
          secondary: const Icon(Icons.fingerprint),
          title: Text(context.t('m1.biometric.option')),
          subtitle: Text(context.t(controller.available ? 'm1.biometric.optionHint' : 'm1.biometric.unavailable')),
          value: controller.enabled,
          // Déjà activé : on peut toujours le désactiver, même sans capteur disponible.
          onChanged: controller.busy || !(controller.available || controller.enabled) ? null : (on) => _toggle(context, on),
        ),
      );
}
