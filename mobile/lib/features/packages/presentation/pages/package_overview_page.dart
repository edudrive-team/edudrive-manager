import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../administration/presentation/state/paged_controller.dart';
import '../../../administration/presentation/widgets/paged_list.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';

/// Secrétariat et admin : forfaits en cours de tous les élèves, filtrés par alerte (§3.3.2).
class PackageOverviewPage extends StatefulWidget {
  const PackageOverviewPage({super.key});

  @override
  State<PackageOverviewPage> createState() => _PackageOverviewPageState();
}

class _PackageOverviewPageState extends State<PackageOverviewPage> {
  /// De la plus urgente à la moins urgente ; null : tous les forfaits.
  static const _filters = [
    null,
    PackageAlert.exhausted,
    PackageAlert.lowBalance,
    PackageAlert.expiringSoon,
    PackageAlert.expired,
  ];

  PagedController<PackageOverviewItem>? controller;
  PackageAlert? alert;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    final overview = M1Scope.of(context).packagesOverview;
    controller ??= PagedController((page) => overview(alert: alert, page: page))..reload();
  }

  @override
  void dispose() {
    controller?.dispose();
    super.dispose();
  }

  /// Un forfait prolongé ou ajusté peut sortir du filtre : la liste est relue au retour.
  Future<void> _open(PackageOverviewItem item) async {
    await Navigator.pushNamed(context, '/admin/students/${item.studentId}/package');
    if (mounted) await controller!.reload();
  }

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.all(16),
            child: Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final a in _filters)
                  ChoiceChip(
                    key: ValueKey('filter-${a?.name ?? 'all'}'),
                    label: Text(a == null ? context.t('m1.list.all') : _alertLabel(context, a)),
                    selected: alert == a,
                    onSelected: (_) {
                      setState(() => alert = a);
                      controller!.reload();
                    },
                  ),
              ],
            ),
          ),
          Expanded(
            child: PagedList<PackageOverviewItem>(
              controller: controller!,
              empty: context.t('m1.overview.empty'),
              itemBuilder: (context, item) {
                final p = item.package;
                return ListTile(
                  key: ValueKey('package-${p.id}'),
                  title: Text('${item.firstName} ${item.lastName}'),
                  subtitle: Text([
                    context.t('m1.overview.line', {
                      'offer': p.offerName,
                      'value': context.minutes(p.availableMinutes),
                      'date': formatDate(p.expiresOn),
                    }),
                    if (p.alerts.isNotEmpty)
                      _filters.nonNulls.where(p.alerts.contains).map((a) => _alertLabel(context, a)).join(' · '),
                  ].join('\n')),
                  leading: Icon(
                    p.alerts.isEmpty ? Icons.card_membership_outlined : Icons.warning_amber_rounded,
                    color: p.alerts.isEmpty ? null : Theme.of(context).colorScheme.error,
                  ),
                  trailing: const Icon(Icons.chevron_right),
                  onTap: () => _open(item),
                );
              },
            ),
          ),
        ],
      );

  static String _alertLabel(BuildContext context, PackageAlert a) => context.t('m1.overview.alert.${a.name}');
}
