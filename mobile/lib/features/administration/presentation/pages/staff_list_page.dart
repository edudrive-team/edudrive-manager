import 'dart:async';

import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../domain/entities/accounts.dart';
import '../state/paged_controller.dart';
import '../widgets/account_fields.dart';
import '../widgets/paged_list.dart';
import '../widgets/student_labels.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Administrateur : moniteurs, secrétaires et administrateurs (§3.4.2).
class StaffListPage extends StatefulWidget {
  const StaffListPage({super.key});

  @override
  State<StaffListPage> createState() => _StaffListPageState();
}

class _StaffListPageState extends State<StaffListPage> {
  PagedController<StaffMember>? controller;
  final query = TextEditingController();
  UserRole? role;
  Timer? _debounce;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final search = M1Scope.of(context).searchStaff;
    controller ??= PagedController((page) => search(role: role, text: query.text.trim(), page: page))..reload();
  }

  @override
  void dispose() {
    _debounce?.cancel();
    query.dispose();
    controller?.dispose();
    super.dispose();
  }

  void _typed(String _) {
    _debounce?.cancel();
    _debounce = Timer(const Duration(milliseconds: 400), controller!.reload);
  }

  /// La fiche ou la création a pu changer la liste.
  Future<void> _open(String path) async {
    await Navigator.pushNamed(context, path);
    if (mounted) await controller!.reload();
  }

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.all(16),
            child: TextField(
              controller: query,
              textInputAction: TextInputAction.search,
              onChanged: _typed,
              decoration: InputDecoration(
                prefixIcon: const Icon(Icons.search),
                label: FittedLabel(context.t('m1.staff.search')),
                hint: FittedLabel(context.t('m1.list.searchHint')),
                border: const OutlineInputBorder(),
              ),
            ),
          ),
          Padding(
            padding: const EdgeInsets.symmetric(horizontal: 16),
            child: Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                FilledButton.tonalIcon(
                  onPressed: () => _open('/admin/staff/new'),
                  icon: const Icon(Icons.person_add_alt_1),
                  label: Text(context.t('m1.staff.add')),
                ),
                for (final r in <UserRole?>[null, ...UserRole.values.where((r) => r.isStaff)])
                  ChoiceChip(
                    label: Text(r == null ? context.t('m1.list.all') : roleLabel(context, r)),
                    selected: role == r,
                    onSelected: (_) {
                      setState(() => role = r);
                      controller!.reload();
                    },
                  ),
              ],
            ),
          ),
          const SizedBox(height: 8),
          Expanded(
            child: PagedList<StaffMember>(
              controller: controller!,
              empty: context.t('m1.staff.empty'),
              itemBuilder: (context, m) => ListTile(
                key: ValueKey('staff-${m.id}'),
                title: Text(m.fullName),
                subtitle: Text([
                  roleLabel(context, m.role),
                  if (m.categories.isNotEmpty) m.categories.join(', '),
                  ?(m.email ?? m.phone),
                ].join(' · ')),
                trailing: m.accountStatus == AccountStatus.active
                    ? null
                    : Text(accountStatusLabel(context, m.accountStatus)),
                onTap: () => _open('/admin/staff/${m.id}'),
              ),
            ),
          ),
        ],
      );
}
