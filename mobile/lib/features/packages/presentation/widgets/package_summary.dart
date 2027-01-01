import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';

String packageStatusLabel(BuildContext context, PackageStatus status) =>
    context.t('m1.packageStatus.${status.name}');

/// Jours restants avant l'expiration (0 le jour même, négatif une fois passée).
int daysUntil(DateTime expiresOn, DateTime today) =>
    DateUtils.dateOnly(expiresOn).difference(DateUtils.dateOnly(today)).inDays;

/// Alertes calculées par le serveur (§3.1.5), de la plus grave à la moins grave.
class PackageAlerts extends StatelessWidget {
  const PackageAlerts({
    super.key,
    required this.package,
    this.forStudent = true,
  });
  final StudentPackage package;

  /// Formulation à la deuxième personne pour l'élève, neutre pour le secrétariat.
  final bool forStudent;

  @override
  Widget build(BuildContext context) {
    final p = package;
    final audience = forStudent ? 'student' : 'staff';
    String text(PackageAlert a) => context.t('m1.alert.$audience.${a.name}', {
      'date': formatDate(p.expiresOn),
      'value': context.minutes(p.availableMinutes),
    });
    final ordered = [
      PackageAlert.expired,
      PackageAlert.exhausted,
      PackageAlert.lowBalance,
      PackageAlert.expiringSoon,
    ].where(p.alerts.contains);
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
                PackageAlert.expired ||
                PackageAlert.expiringSoon => Icons.event_busy_outlined,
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
    final remaining = days > 1
        ? context.t('m1.package.daysLeft', {'value': '$days'})
        : context.t(
            days == 1
                ? 'm1.package.expiresTomorrow'
                : days == 0
                ? 'm1.package.expiresToday'
                : 'm1.package.expiredShort',
          );
    return Card(
      child: Padding(
        padding: const EdgeInsets.all(20),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            Wrap(
              spacing: 12,
              runSpacing: 8,
              crossAxisAlignment: WrapCrossAlignment.center,
              children: [
                Text(p.offerName, style: theme.textTheme.titleLarge),
                AppStatusChip(
                  context.t('m1.package.licenseStatus', {
                    'category': p.licenseCategory,
                    'status': packageStatusLabel(context, p.status),
                  }),
                ),
              ],
            ),
            const SizedBox(height: 16),
            Text(
              context.t('m1.package.remaining'),
              style: theme.textTheme.labelLarge,
            ),
            Text(
              context.minutes(p.availableMinutes),
              key: const Key('available-minutes'),
              style: theme.textTheme.displaySmall?.copyWith(
                color: theme.colorScheme.primary,
              ),
            ),
            Text(
              context.t('m1.package.outOf', {
                'value': context.minutes(p.totalMinutes),
              }),
              style: theme.textTheme.bodySmall,
            ),
            const SizedBox(height: 12),
            ClipRRect(
              borderRadius: BorderRadius.circular(8),
              child: LinearProgressIndicator(
                value: p.usedRatio,
                minHeight: 10,
                semanticsLabel: context.t('m1.package.usedRatio'),
              ),
            ),
            const SizedBox(height: 16),
            Wrap(
              spacing: 12,
              runSpacing: 12,
              children: [
                _Figure(
                  label: context.t('m1.package.available'),
                  value: context.minutes(p.availableMinutes),
                  icon: Icons.timer_outlined,
                ),
                _Figure(
                  label: context.t('m1.package.held'),
                  hint: context.t('m1.package.heldHint'),
                  value: context.minutes(p.heldMinutes),
                  icon: Icons.lock_clock_outlined,
                ),
                _Figure(
                  label: context.t('m1.package.consumed'),
                  value: context.minutes(p.consumedMinutes),
                  icon: Icons.check_circle_outline,
                ),
                _Figure(
                  label: context.t('m1.package.mockExams'),
                  value: '${p.remainingMockExams} / ${p.totalMockExams}',
                  icon: Icons.quiz_outlined,
                ),
              ],
            ),
            const Divider(height: 32),
            ListTile(
              contentPadding: EdgeInsets.zero,
              leading: const Icon(Icons.event_outlined),
              title: Text(
                context.t('m1.package.expiresOn', {
                  'date': formatDate(p.expiresOn),
                }),
              ),
              subtitle: Text(
                '${context.t('m1.package.startedOn', {'date': formatDate(p.startsOn)})} · $remaining',
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Figure extends StatelessWidget {
  const _Figure({
    required this.label,
    required this.value,
    required this.icon,
    this.hint,
  });
  final String label, value;
  final String? hint;
  final IconData icon;

  @override
  Widget build(BuildContext context) {
    return Tooltip(
      message: hint ?? label,
      child: SizedBox(
        width: 142,
        child: MetricCard(label: label, value: value, icon: icon),
      ),
    );
  }
}
