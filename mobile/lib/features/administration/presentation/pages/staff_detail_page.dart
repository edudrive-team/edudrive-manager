import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../widgets/account_fields.dart';
import '../widgets/account_status_button.dart';
import '../widgets/invitation_status.dart';
import '../widgets/pending_contacts_card.dart';

/// Administrateur : coordonnées, catégories enseignées et statut d'un membre du personnel.
class StaffDetailPage extends StatelessWidget {
  const StaffDetailPage({super.key, required this.staffId});
  final String staffId;

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context);
    return M1AsyncView<StaffMember>(
      identity: staffId,
      load: () => d.manageStaff.member(staffId),
      builder: (context, member, reload) => ListView(
        padding: const EdgeInsets.all(20),
        children: [
          Text(member.fullName, style: Theme.of(context).textTheme.headlineSmall),
          Text(roleLabel(context, member.role)),
          const SizedBox(height: 6),
          InvitationStatus(
            status: member.accountStatus,
            invitedAt: member.invitedAt,
            resend: d.can(AdminPermission.staffManage)
                ? () => d.accountContacts.resendInvitation(AccountKind.staff, staffId)
                : null,
            onChanged: reload,
          ),
          PendingContactsCard(
            contacts: member.pending,
            verification:
                d.can(AdminPermission.staffManage) ? d.accountContacts.of(AccountKind.staff, staffId) : null,
            activated: member.accountStatus != AccountStatus.pending,
            onChanged: reload,
          ),
          // Le serveur refuse qu'un administrateur change le statut de son propre compte.
          if (member.id != d.userId && d.can(AdminPermission.accountManage))
            Align(
              alignment: AlignmentDirectional.centerStart,
              child: Padding(
                padding: const EdgeInsets.only(top: 8),
                child: AccountStatusButton(
                  userId: member.id,
                  name: member.fullName,
                  status: member.accountStatus,
                  onChanged: reload,
                ),
              ),
            ),
          const SizedBox(height: 16),
          _StaffForm(key: ValueKey(member.version), member: member, reload: reload),
        ],
      ),
    );
  }
}

class _StaffForm extends StatefulWidget {
  const _StaffForm({super.key, required this.member, required this.reload});
  final StaffMember member;
  final Future<void> Function() reload;

  @override
  State<_StaffForm> createState() => _StaffFormState();
}

class _StaffFormState extends State<_StaffForm> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();

  /// Dernier état connu du serveur : les deux enregistrements ont chacun leur version.
  late StaffMember saved = widget.member;
  late final firstName = TextEditingController(text: saved.firstName),
      lastName = TextEditingController(text: saved.lastName),
      email = TextEditingController(text: saved.email),
      phone = TextEditingController(text: saved.phone);
  late Set<String> categories = saved.categories.toSet();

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
    final staff = M1Scope.of(context).manageStaff, messenger = ScaffoldMessenger.of(context);
    final done = context.t('m1.saved');
    final ok = await controller.run(() async {
      saved = await staff.update(
        saved,
        StaffChanges(
          firstName: firstName.text.trim(),
          lastName: lastName.text.trim(),
          email: textOrNull(email),
          phone: textOrNull(phone),
        ),
      );
      if (saved.role == UserRole.instructor && !setEquals(categories, saved.categories.toSet())) {
        saved = await staff.setCategories(saved, categories);
      }
    });
    if (!ok) return;
    messenger.showSnackBar(SnackBar(content: Text(done)));
    await widget.reload();
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final idle = !controller.busy;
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
                EmailField(controller: email, enabled: idle, saved: saved.email),
                const SizedBox(height: 12),
                PhoneField(controller: phone, enabled: idle, saved: saved.phone),
                const ContactChangeHint(),
                if (saved.role == UserRole.instructor) ...[
                  const SizedBox(height: 16),
                  CategoryChips(
                    load: M1Scope.of(context).offeredCategories.call,
                    selected: categories,
                    onChanged: idle ? (v) => setState(() => categories = v) : null,
                  ),
                ],
                AuthSubmit(controller: controller, label: context.t('m1.save'), onPressed: submit),
                if (controller.failure?.code == 'STALE_VERSION')
                  TextButton(onPressed: widget.reload, child: Text(context.t('m1.reload'))),
              ],
            ),
          );
        },
      );
}
