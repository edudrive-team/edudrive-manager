import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/usecases/administration_usecases.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Choix du moniteur référent (§3.3.1) parmi ceux qui enseignent la catégorie de l'élève.
///
/// Se ferme avec `true` après l'enregistrement.
class ReferentDialog extends StatefulWidget {
  const ReferentDialog({super.key, required this.student, required this.staff, required this.update});
  final StudentAccount student;
  final SearchStaff staff;
  final UpdateStudent update;

  @override
  State<ReferentDialog> createState() => _ReferentDialogState();
}

class _ReferentDialogState extends State<ReferentDialog> {
  /// Valeur de la liste pour « aucun référent » ; null : rien de choisi.
  static const _none = '';

  final controller = AuthFormController();
  late Future<List<StaffMember>> instructors = _load();
  String? choice;

  Future<List<StaffMember>> _load() async {
    final list = await widget.staff.qualifiedInstructors(widget.student.licenseCategory);
    final saved = widget.student.referentInstructorId;
    // Référent actuel non habilité : aucune présélection, il faut en choisir un autre.
    if (saved == null) {
      choice = _none;
    } else if (list.any((m) => m.id == saved)) {
      choice = saved;
    }
    return list;
  }

  @override
  void dispose() {
    controller.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final id = choice == _none ? null : choice;
    final saved = await controller.run(() => widget.update.setReferent(widget.student, id));
    if (saved && mounted) Navigator.pop(context, true);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) => FutureBuilder<List<StaffMember>>(
          future: instructors,
          builder: (context, snapshot) {
            final list = snapshot.data, failure = controller.failure, idle = !controller.busy;
            final changed = choice != null && choice != (widget.student.referentInstructorId ?? _none);
            return AlertDialog(
              title: Text(context.t('m1.referent.change')),
              content: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(context.t('m1.referent.hint', {'category': widget.student.licenseCategory})),
                  const SizedBox(height: 12),
                  if (snapshot.connectionState != ConnectionState.done)
                    const LinearProgressIndicator()
                  else if (list == null) ...[
                    Text(context.t('m1.referent.unavailable')),
                    TextButton(
                      onPressed: () => setState(() => instructors = _load()),
                      child: Text(context.t('m1.retry')),
                    ),
                  ] else ...[
                    if (list.isEmpty)
                      Padding(
                        padding: const EdgeInsets.only(bottom: 12),
                        child: Text(context.t('m1.referent.nobody', {'category': widget.student.licenseCategory})),
                      ),
                    DropdownButtonFormField<String>(
                      key: const Key('referent'),
                      initialValue: choice,
                      isExpanded: true,
                      decoration: InputDecoration(label: FittedLabel(context.t('m1.referent.label'))),
                      items: [
                        DropdownMenuItem(value: _none, child: FittedLabel(context.t('m1.detail.noReferent'))),
                        for (final m in list) DropdownMenuItem(value: m.id, child: FittedLabel(m.fullName)),
                      ],
                      onChanged: idle ? (v) => setState(() => choice = v) : null,
                    ),
                  ],
                  if (failure != null)
                    Padding(
                      padding: const EdgeInsets.only(top: 12),
                      child: Text(
                        authFailureMessage(context, failure),
                        key: const Key('referent-error'),
                        style: TextStyle(color: Theme.of(context).colorScheme.error),
                      ),
                    ),
                ],
              ),
              actions: [
                TextButton(onPressed: idle ? () => Navigator.pop(context) : null, child: Text(context.t('m1.cancel'))),
                FilledButton(onPressed: idle && changed ? _save : null, child: Text(context.t('m1.save'))),
              ],
            );
          },
        ),
      );
}
