import 'package:material_ui/material_ui.dart';

import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';

String packageStatusLabel(PackageStatus status) => switch (status) {
      PackageStatus.active => 'Actif',
      PackageStatus.exhausted => 'Épuisé',
      PackageStatus.expired => 'Expiré',
      PackageStatus.cancelled => 'Annulé',
    };

/// Jours restants avant l'expiration (0 le jour même, négatif une fois passée).
int daysUntil(DateTime expiresOn, DateTime today) =>
    DateUtils.dateOnly(expiresOn).difference(DateUtils.dateOnly(today)).inDays;

/// Alertes calculées par le serveur (§3.1.5), de la plus grave à la moins grave.
class PackageAlerts extends StatelessWidget {
  const PackageAlerts({super.key, required this.package, this.forStudent = true});
  final StudentPackage package;

  /// Formulation à la deuxième personne pour l'élève, neutre pour le secrétariat.
  final bool forStudent;

  @override
  Widget build(BuildContext context) {
    final p = package;
    String text(PackageAlert a) => switch (a) {
          PackageAlert.expired => forStudent
              ? 'Votre forfait a expiré le ${formatDate(p.expiresOn)}. Adressez-vous au secrétariat.'
              : 'Forfait expiré le ${formatDate(p.expiresOn)}.',
          PackageAlert.exhausted => forStudent
              ? 'Votre forfait est épuisé : plus aucune minute disponible pour réserver.'
              : 'Forfait épuisé : aucune minute disponible.',
          PackageAlert.lowBalance => forStudent
              ? 'Solde faible : il vous reste ${formatMinutes(p.availableMinutes)} de conduite.'
              : 'Solde faible : ${formatMinutes(p.availableMinutes)} disponibles.',
          PackageAlert.expiringSoon => forStudent
              ? 'Votre forfait expire bientôt, le ${formatDate(p.expiresOn)}.'
              : 'Expiration proche : le ${formatDate(p.expiresOn)}.',
        };
    final ordered = [PackageAlert.expired, PackageAlert.exhausted, PackageAlert.lowBalance, PackageAlert.expiringSoon]
        .where(p.alerts.contains);
    final scheme = Theme.of(context).colorScheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        for (final a in ordered)
          Card(
            color: a == PackageAlert.expired || a == PackageAlert.exhausted
                ? scheme.errorContainer
                : scheme.tertiaryContainer,
            child: ListTile(
              leading: Icon(switch (a) {
                PackageAlert.expired || PackageAlert.expiringSoon => Icons.event_busy_outlined,
                _ => Icons.warning_amber_rounded,
              }),
              title: Text(text(a)),
            ),
          ),
      ],
    );
  }
}

/// Solde d'un forfait : disponible, retenu, consommé, dates et examens blancs.
class PackageSummary extends StatelessWidget {
  const PackageSummary({super.key, required this.package, required this.today});
  final StudentPackage package;
  final DateTime today;

  @override
  Widget build(BuildContext context) {
    final p = package, theme = Theme.of(context);
    final days = daysUntil(p.expiresOn, today);
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Row(
              children: [
                Expanded(child: Text(p.offerName, style: theme.textTheme.titleLarge)),
                Chip(label: Text('Permis ${p.licenseCategory} · ${packageStatusLabel(p.status)}')),
              ],
            ),
            const SizedBox(height: 16),
            Text('Minutes restantes', style: theme.textTheme.labelLarge),
            Text(
              formatMinutes(p.availableMinutes),
              key: const Key('available-minutes'),
              style: theme.textTheme.displaySmall?.copyWith(color: theme.colorScheme.primary),
            ),
            Text('sur ${formatMinutes(p.totalMinutes)} achetées', style: theme.textTheme.bodySmall),
            const SizedBox(height: 12),
            ClipRRect(
              borderRadius: BorderRadius.circular(8),
              child: LinearProgressIndicator(
                value: p.usedRatio,
                minHeight: 10,
                semanticsLabel: 'Part du forfait utilisée',
              ),
            ),
            const SizedBox(height: 16),
            Wrap(
              spacing: 12,
              runSpacing: 12,
              children: [
                _Figure(label: 'Disponibles', value: formatMinutes(p.availableMinutes), icon: Icons.timer_outlined),
                _Figure(
                  label: 'Retenues',
                  hint: 'Leçons confirmées à venir',
                  value: formatMinutes(p.heldMinutes),
                  icon: Icons.lock_clock_outlined,
                ),
                _Figure(label: 'Consommées', value: formatMinutes(p.consumedMinutes), icon: Icons.check_circle_outline),
                _Figure(
                  label: 'Examens blancs',
                  value: '${p.remainingMockExams} / ${p.totalMockExams}',
                  icon: Icons.quiz_outlined,
                ),
              ],
            ),
            const Divider(height: 32),
            ListTile(
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.event_outlined),
              title: Text('Expire le ${formatDate(p.expiresOn)}'),
              subtitle: Text(
                'Débuté le ${formatDate(p.startsOn)} · ${days > 1 ? 'encore $days jours' : days == 1 ? 'expire demain' : days == 0 ? 'expire aujourd’hui' : 'expiré'}',
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Figure extends StatelessWidget {
  const _Figure({required this.label, required this.value, required this.icon, this.hint});
  final String label, value;
  final String? hint;
  final IconData icon;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    return Tooltip(
      message: hint ?? label,
      child: Container(
        width: 150,
        padding: const EdgeInsets.all(12),
        decoration: BoxDecoration(
          color: theme.colorScheme.surfaceContainerHighest,
          borderRadius: BorderRadius.circular(12),
        ),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Icon(icon, size: 20),
            const SizedBox(height: 6),
            Text(value, style: theme.textTheme.titleMedium),
            Text(label, style: theme.textTheme.bodySmall),
          ],
        ),
      ),
    );
  }
}
