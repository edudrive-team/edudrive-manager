import 'package:material_ui/material_ui.dart';

import '../../../auth/domain/entities/user_role.dart';

String studentStatusLabel(StudentStatus status) => switch (status) {
      StudentStatus.active => 'En formation',
      StudentStatus.suspended => 'Suspendu',
      StudentStatus.completed => 'Formation terminée',
      StudentStatus.archived => 'Archivé',
    };

String accountStatusLabel(AccountStatus status) => switch (status) {
      AccountStatus.pending => 'Compte à activer',
      AccountStatus.active => 'Compte actif',
      AccountStatus.disabled => 'Compte désactivé',
      AccountStatus.locked => 'Compte verrouillé',
    };

class StudentStatusChip extends StatelessWidget {
  const StudentStatusChip(this.status, {super.key});
  final StudentStatus status;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Chip(
      visualDensity: VisualDensity.compact,
      label: Text(studentStatusLabel(status)),
      backgroundColor: switch (status) {
        StudentStatus.active => scheme.primaryContainer,
        StudentStatus.suspended => scheme.errorContainer,
        _ => scheme.surfaceContainerHighest,
      },
    );
  }
}
