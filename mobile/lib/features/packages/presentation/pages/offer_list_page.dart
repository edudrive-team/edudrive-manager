import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';

/// Administrateur : catalogue des forfaits, offres retirées comprises (§3.4.2).
class OfferListPage extends StatelessWidget {
  const OfferListPage({super.key});

  @override
  Widget build(BuildContext context) => M1AsyncView<List<PackageOffer>>(
        load: M1Scope.of(context).offers.call,
        builder: (context, offers, reload) {
          /// La fiche ou la création a pu changer la liste.
          Future<void> open(String path) async {
            await Navigator.pushNamed(context, path);
            if (context.mounted) await reload();
          }

          return RefreshIndicator(
            onRefresh: reload,
            child: ListView(
              padding: const EdgeInsets.all(16),
              children: [
                Align(
                  alignment: AlignmentDirectional.centerStart,
                  child: FilledButton.tonalIcon(
                    onPressed: () => open('/admin/offers/new'),
                    icon: const Icon(Icons.add_card_outlined),
                    label: Text(context.t('m1.offer.add')),
                  ),
                ),
                const SizedBox(height: 8),
                if (offers.isEmpty) EmptyView(context.t('m1.offer.empty'), icon: Icons.card_membership_outlined),
                for (final o in offers)
                  ListTile(
                    key: ValueKey('offer-${o.id}'),
                    title: Text(o.name),
                    subtitle: Text(context.t('m1.offer.line', {
                      'category': o.licenseCategory,
                      'duration': context.minutes(o.drivingMinutes),
                      'exams': '${o.mockExams}',
                      'days': '${o.validityDays}',
                    })),
                    trailing: o.active ? null : Text(context.t('m1.offer.retired')),
                    onTap: () => open('/admin/offers/${o.id}'),
                  ),
              ],
            ),
          );
        },
      );
}
