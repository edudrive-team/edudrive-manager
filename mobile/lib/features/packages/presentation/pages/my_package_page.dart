import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';
import '../widgets/package_summary.dart';

/// Espace élève : solde du forfait, date d'expiration et alertes.
class MyPackagePage extends StatelessWidget {
  const MyPackagePage({super.key, this.clock = DateTime.now});
  final DateTime Function() clock;

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context);
    return M1AsyncView<StudentPackage?>(
      load: d.myPackage.call,
      builder: (context, package, reload) => RefreshIndicator(
        onRefresh: reload,
        child: ListView(
          padding: const EdgeInsets.all(20),
          children: [
            if (package == null)
              const EmptyView(
                'Vous n’avez pas encore de forfait. Adressez-vous au secrétariat de l’auto-école.',
                icon: Icons.card_membership_outlined,
              )
            else ...[
              PackageAlerts(package: package),
              PackageSummary(package: package, today: clock()),
              const SizedBox(height: 12),
              OutlinedButton.icon(
                onPressed: () => Navigator.pushNamed(context, '/packages/mine/ledger'),
                icon: const Icon(Icons.receipt_long_outlined),
                label: const Text('Historique des mouvements'),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
