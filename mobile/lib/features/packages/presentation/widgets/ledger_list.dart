import 'package:material_ui/material_ui.dart';

import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';

String ledgerTypeLabel(LedgerEntryType type) => switch (type) {
      LedgerEntryType.credit => 'Crédit du forfait',
      LedgerEntryType.hold => 'Retenue pour une leçon',
      LedgerEntryType.release => 'Retenue libérée',
      LedgerEntryType.settle => 'Leçon décomptée',
      LedgerEntryType.adjust => 'Ajustement',
      LedgerEntryType.mockExam => 'Examen blanc',
    };

IconData _icon(LedgerEntryType type) => switch (type) {
      LedgerEntryType.credit => Icons.add_card_outlined,
      LedgerEntryType.hold => Icons.lock_clock_outlined,
      LedgerEntryType.release => Icons.lock_open_outlined,
      LedgerEntryType.settle => Icons.directions_car_outlined,
      LedgerEntryType.adjust => Icons.tune,
      LedgerEntryType.mockExam => Icons.quiz_outlined,
    };

/// Mouvements du registre d'un forfait, du plus récent au plus ancien.
class LedgerList extends StatelessWidget {
  const LedgerList({super.key, required this.entries});
  final List<LedgerEntry> entries;

  @override
  Widget build(BuildContext context) {
    if (entries.isEmpty) return const EmptyView('Aucun mouvement pour ce forfait.', icon: Icons.receipt_long_outlined);
    final sorted = [...entries]..sort((a, b) => b.createdAt.compareTo(a.createdAt));
    final theme = Theme.of(context);
    return Column(
      children: [
        for (final e in sorted)
          ListTile(
            key: ValueKey('ledger-${e.id}'),
            leading: CircleAvatar(child: Icon(_icon(e.type), size: 20)),
            title: Text(ledgerTypeLabel(e.type)),
            subtitle: Text([
              formatDateTime(e.createdAt),
              if (e.reason != null && e.reason!.isNotEmpty) 'Motif : ${e.reason}',
            ].join('\n')),
            isThreeLine: e.reason != null && e.reason!.isNotEmpty,
            trailing: e.type == LedgerEntryType.mockExam && e.minutesDelta == 0
                ? null
                : Text(
                    formatDelta(e.minutesDelta),
                    style: theme.textTheme.titleMedium?.copyWith(
                      color: e.minutesDelta < 0 ? theme.colorScheme.error : theme.colorScheme.primary,
                    ),
                  ),
          ),
      ],
    );
  }
}
