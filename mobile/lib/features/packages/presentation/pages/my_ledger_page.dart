import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';
import '../widgets/ledger_list.dart';

/// Espace élève : historique du registre de son forfait (crédits, retenues, décomptes...).
class MyLedgerPage extends StatelessWidget {
  const MyLedgerPage({super.key});

  @override
  Widget build(BuildContext context) {
    final d = M1Scope.of(context);
    return M1AsyncView<List<LedgerEntry>>(
      load: d.myLedger.call,
      builder: (context, entries, reload) => RefreshIndicator(
        onRefresh: reload,
        child: ListView(
          padding: const EdgeInsets.symmetric(vertical: 12),
          children: [
            Padding(
              padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 8),
              child: Text(context.t('m1.ledger.explain')),
            ),
            LedgerList(entries: entries),
          ],
        ),
      ),
    );
  }
}
