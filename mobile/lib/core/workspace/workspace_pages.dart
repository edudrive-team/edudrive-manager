import 'package:material_ui/material_ui.dart';

import '../../features/auth/domain/entities/user_role.dart';
import '../../features/booking/domain/entities/booking_drafts.dart';
import '../../features/booking/domain/entities/booking_models.dart';
import '../../features/pedagogy/presentation/pages/learning_book_page.dart';
import '../../features/pedagogy/presentation/pages/session_page.dart';
import '../config/m1_dependencies.dart';
import '../config/m2_dependencies.dart';
import '../localization/app_strings.dart';
import '../theme/app_theme.dart';
import '../widgets/app_components.dart';
import '../widgets/async_panel.dart';

String roleLabel(UserRole? role) => switch (role) {
  UserRole.student => 'ux.roleStudent',
  UserRole.instructor => 'ux.roleInstructor',
  UserRole.secretary => 'ux.roleSecretary',
  UserRole.admin => 'ux.roleAdmin',
  null => 'ux.myAccount',
};

class WorkspaceLink {
  const WorkspaceLink(this.title, this.icon, this.open);
  final String title;
  final IconData icon;
  final VoidCallback open;
}

class WorkspaceMenu extends StatelessWidget {
  const WorkspaceMenu({
    super.key,
    required this.title,
    required this.icon,
    required this.groups,
    this.subtitle,
  });
  final String title;
  final String? subtitle;
  final IconData icon;
  final List<List<WorkspaceLink>> groups;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return ListView(
      padding: const EdgeInsets.all(EduSpace.page),
      children: [
        Padding(
          padding: const EdgeInsetsDirectional.only(top: 6, bottom: 22),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(icon, size: 28, color: theme.colorScheme.secondary),
              const SizedBox(height: 10),
              Text(context.t(title), style: theme.textTheme.headlineMedium),
              if (subtitle != null) ...[
                const SizedBox(height: 6),
                Text(context.t(subtitle!), style: theme.textTheme.bodyLarge),
              ],
            ],
          ),
        ),
        for (final group in groups.where((group) => group.isNotEmpty))
          Padding(
            padding: const EdgeInsets.only(bottom: EduSpace.md),
            child: AppCard(
              padding: EdgeInsets.zero,
              child: Column(
                children: [
                  for (var i = 0; i < group.length; i++) ...[
                    if (i != 0)
                      const Divider(height: 1, indent: 16, endIndent: 16),
                    ListTile(
                      leading: Icon(
                        group[i].icon,
                        color: theme.colorScheme.secondary,
                      ),
                      title: Text(
                        context.t(group[i].title),
                        style: theme.textTheme.titleMedium,
                      ),
                      trailing: const Icon(Icons.chevron_right),
                      onTap: group[i].open,
                    ),
                  ],
                ],
              ),
            ),
          ),
      ],
    );
  }
}

class AccountPage extends StatelessWidget {
  const AccountPage({
    super.key,
    this.role,
    this.onSignOut,
    required this.onMessages,
    this.onFleet,
  });
  final UserRole? role;
  final Future<void> Function()? onSignOut;
  final VoidCallback onMessages;
  final VoidCallback? onFleet;

  Future<void> _logout(BuildContext context) async {
    final accepted = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text(context.t('ux.confirmSignOut')),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context, false),
            child: Text(context.t('cancel')),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, true),
            child: Text(context.t('m1.menu.signOut')),
          ),
        ],
      ),
    );
    if (accepted == true && context.mounted) await onSignOut?.call();
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final theme = Theme.of(context);
    return ListView(
      padding: const EdgeInsets.all(EduSpace.page),
      children: [
        AppCard(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Icon(
                Icons.account_circle_outlined,
                size: 42,
                color: theme.colorScheme.secondary,
              ),
              const SizedBox(height: 10),
              Text(d.session.displayName, style: theme.textTheme.headlineSmall),
              const SizedBox(height: 8),
              AppStatusChip(context.t(roleLabel(role)), tone: StatusTone.good),
            ],
          ),
        ),
        const SizedBox(height: 16),
        AppCard(
          padding: EdgeInsets.zero,
          child: Column(
            children: [
              if (role == UserRole.student && M1Scope.maybeOf(context) != null)
                ListTile(
                  leading: const Icon(Icons.account_balance_wallet_outlined),
                  title: Text(context.t('m1.route.myPackage')),
                  onTap: () => Navigator.pushNamed(context, '/packages/mine'),
                ),
              if (M1Scope.maybeOf(context) != null)
                ListTile(
                  leading: const Icon(Icons.manage_accounts_outlined),
                  title: Text(context.t('m1.route.profile')),
                  onTap: () => Navigator.pushNamed(context, '/profile'),
                ),
              if (onFleet != null)
                ListTile(
                  leading: const Icon(Icons.directions_car_outlined),
                  title: Text(context.t('ux.fleet')),
                  onTap: onFleet,
                ),
              ListTile(
                leading: const Icon(Icons.notifications_none),
                title: Text(context.t('ux.messages')),
                onTap: onMessages,
              ),
              if (onSignOut != null)
                ListTile(
                  key: const Key('workspace-sign-out'),
                  leading: const Icon(Icons.logout),
                  title: Text(context.t('m1.menu.signOut')),
                  onTap: () => _logout(context),
                ),
            ],
          ),
        ),
      ],
    );
  }
}

class InstructorStudentsPage extends StatelessWidget {
  const InstructorStudentsPage({super.key});

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final day = d.time.dayStart(d.api.serverNow);
    return AsyncPanel<List<Lesson>>(
      revision: d.realtime.revision,
      load: () => d.booking.lessons(
        CalendarQuery(
          start: d.time.addDays(day, -14),
          end: d.time.addDays(day, 14),
          instructorId: d.session.instructorId,
        ),
      ),
      builder: (lessons) {
        final byStudent = <String, List<Lesson>>{};
        for (final lesson in lessons) {
          byStudent.putIfAbsent(lesson.studentId, () => []).add(lesson);
        }
        return ListView(
          padding: const EdgeInsets.all(EduSpace.page),
          children: [
            SectionHeader(context.t('ux.assignedStudents')),
            Text(context.t('ux.assignedBody')),
            const SizedBox(height: 16),
            if (byStudent.isEmpty)
              EmptyState(context.t('empty'), icon: Icons.people_outline),
            for (final entry in byStudent.entries)
              Card(
                child: ExpansionTile(
                  leading: const Icon(Icons.person_outline),
                  title: Text(
                    d.names[entry.key]?.label ??
                        context.t('ux.learnerNumber', {
                          'value': entry.key.split('-').last,
                        }),
                  ),
                  subtitle: Text(
                    context.t('ux.sessionCount', {
                      'value': '${entry.value.length}',
                    }),
                  ),
                  children: [
                    ListTile(
                      leading: const Icon(Icons.menu_book_outlined),
                      title: Text(context.t('ux.learningBook')),
                      onTap: () => Navigator.push(
                        context,
                        MaterialPageRoute<void>(
                          builder: (_) =>
                              LearningBookPage(studentId: entry.key),
                        ),
                      ),
                    ),
                    for (final lesson in entry.value)
                      ListTile(
                        title: Text(lesson.type.name),
                        subtitle: Text(
                          d.time.date(
                            lesson.start,
                            Localizations.localeOf(context).languageCode,
                          ),
                        ),
                        trailing: const Icon(Icons.chevron_right),
                        onTap: () => Navigator.push(
                          context,
                          MaterialPageRoute<void>(
                            builder: (_) => SessionPage(
                              lessonId: lesson.id,
                              studentId: entry.key,
                            ),
                          ),
                        ),
                      ),
                  ],
                ),
              ),
          ],
        );
      },
    );
  }
}
