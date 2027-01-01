import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/config/m1_dependencies.dart';
import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../state/student_search_controller.dart';
import '../widgets/student_labels.dart';

/// Secrétariat et admin : liste des élèves, recherche par nom, email ou téléphone, filtre d'état.
class StudentListPage extends StatefulWidget {
  const StudentListPage({super.key});

  @override
  State<StudentListPage> createState() => _StudentListPageState();
}

class _StudentListPageState extends State<StudentListPage> {
  StudentSearchController? controller;
  final query = TextEditingController();
  Timer? _debounce;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    controller ??= StudentSearchController(M1Scope.of(context).searchStudents)
      ..search();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    query.dispose();
    controller?.dispose();
    super.dispose();
  }

  void _typed(String value) {
    _debounce?.cancel();
    _debounce = Timer(
      const Duration(milliseconds: 400),
      () => controller!.search(text: value),
    );
  }

  void _submitted(String value) {
    _debounce?.cancel();
    controller!.search(text: value);
  }

  @override
  Widget build(BuildContext context) {
    final c = controller!;
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(16, 16, 16, 8),
            child: TextField(
              controller: query,
              textInputAction: TextInputAction.search,
              onChanged: _typed,
              onSubmitted: _submitted,
              decoration: InputDecoration(
                prefixIcon: const Icon(Icons.search),
                label: FittedLabel(context.t('m1.list.search')),
                hint: FittedLabel(context.t('m1.list.searchHint')),
                border: const OutlineInputBorder(),
              ),
            ),
          ),
          if (M1Scope.of(context).can(AdminPermission.studentManage))
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
              child: Align(
                alignment: AlignmentDirectional.centerStart,
                child: FilledButton.tonalIcon(
                  onPressed: () async {
                    await Navigator.pushNamed(context, '/admin/students/new');
                    c.search();
                  },
                  icon: const Icon(Icons.person_add_alt_1),
                  label: Text(context.t('m1.list.register')),
                ),
              ),
            ),
          SingleChildScrollView(
            scrollDirection: Axis.horizontal,
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Row(
              children: [
                for (final s in <StudentStatus?>[null, ...StudentStatus.values])
                  Padding(
                    padding: const EdgeInsetsDirectional.only(end: 8),
                    child: ChoiceChip(
                      label: Text(
                        s == null
                            ? context.t('m1.list.all')
                            : studentStatusLabel(context, s),
                      ),
                      selected: c.status == s,
                      onSelected: (_) =>
                          c.search(status: s, clearStatus: s == null),
                    ),
                  ),
              ],
            ),
          ),
          if (!c.loading && c.error == null)
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 0),
              child: Text(
                context.t(
                  c.total <= 1 ? 'm1.list.countOne' : 'm1.list.countMany',
                  {'value': '${c.total}'},
                ),
                style: Theme.of(context).textTheme.labelLarge,
              ),
            ),
          Expanded(child: _results(c)),
        ],
      ),
    );
  }

  Widget _results(StudentSearchController c) {
    if (c.loading) return const LoadingState();
    if (c.error != null && c.items.isEmpty) {
      return FailureView(error: c.error!, onRetry: c.search);
    }
    if (c.items.isEmpty) {
      return EmptyView(
        context.t(
          c.text.isEmpty && c.status == null
              ? 'm1.list.emptyAll'
              : 'm1.list.emptySearch',
        ),
        icon: Icons.person_search_outlined,
      );
    }
    return RefreshIndicator(
      onRefresh: c.search,
      child: NotificationListener<ScrollNotification>(
        onNotification: (n) {
          if (n.metrics.extentAfter < 200) c.loadMore();
          return false;
        },
        child: ListView.separated(
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          itemCount: c.items.length + (c.hasMore || c.error != null ? 1 : 0),
          separatorBuilder: (_, _) => const SizedBox(height: 8),
          itemBuilder: (context, i) {
            if (i == c.items.length) {
              return c.error != null
                  ? Center(
                      child: TextButton(
                        onPressed: c.loadMore,
                        child: Text(failureMessage(context, c.error)),
                      ),
                    )
                  : const Padding(
                      padding: EdgeInsets.all(16),
                      child: Center(child: CircularProgressIndicator()),
                    );
            }
            final s = c.items[i];
            return Card(
              child: ListTile(
                key: ValueKey('student-${s.id}'),
                leading: CircleAvatar(child: Text(_initials(s))),
                title: Text(s.fullName),
                subtitle: Text(
                  [
                    context.t('m1.list.license', {'value': s.licenseCategory}),
                    s.email ?? s.phone ?? '',
                  ].where((v) => v.isNotEmpty).join(' · '),
                ),
                trailing: StudentStatusChip(s.studentStatus),
                // La fiche permet de modifier l'élève : la liste a pu changer.
                onTap: () async {
                  await Navigator.pushNamed(context, '/admin/students/${s.id}');
                  if (context.mounted) c.search();
                },
              ),
            );
          },
        ),
      ),
    );
  }

  static String _initials(StudentAccount s) =>
      '${s.firstName.isEmpty ? '' : s.firstName[0]}${s.lastName.isEmpty ? '' : s.lastName[0]}'
          .toUpperCase();
}
