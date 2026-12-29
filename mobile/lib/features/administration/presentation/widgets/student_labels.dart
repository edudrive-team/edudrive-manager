import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/user_role.dart';

String studentStatusLabel(BuildContext context, StudentStatus status) => context.t('m1.studentStatus.${status.name}');

String accountStatusLabel(BuildContext context, AccountStatus status) => context.t('m1.accountStatus.${status.name}');

class StudentStatusChip extends StatelessWidget {
  const StudentStatusChip(this.status, {super.key});
  final StudentStatus status;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Chip(
      visualDensity: VisualDensity.compact,
      label: Text(studentStatusLabel(context, status)),
      backgroundColor: switch (status) {
        StudentStatus.active => scheme.primaryContainer,
        StudentStatus.suspended => scheme.errorContainer,
        _ => scheme.surfaceContainerHighest,
      },
    );
  }
}
