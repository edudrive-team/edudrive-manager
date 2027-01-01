import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/widgets/async_panel.dart';

class ReadinessPage extends StatelessWidget {
  const ReadinessPage({super.key, required this.studentId});
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    final number = NumberFormat.percentPattern(locale);
    final base = '/api/v1/exams/students/$studentId';
    return AppScaffold(
      title: Text(context.t('ux.readiness')),
      body: AsyncPanel<List<dynamic>>(
        identity: studentId,
        load: () => Future.wait<dynamic>([
          d.api.request('GET', '$base/readiness'),
          d.api.request('GET', '$base/mock'),
        ]),
        builder: (data) {
          final ready = data[0] as Map<String, dynamic>;
          final history = data[1] as List<dynamic>;
          final score = (ready['score'] as num) / 100;
          final eligible = ready['eligible'] == true;
          final advised = DateTime.tryParse(
            ready['advisedDate']?.toString() ?? '',
          );
          return ListView(
            padding: const EdgeInsets.all(20),
            children: [
              AppCard(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    SectionHeader(context.t('ux.readinessScore')),
                    Text(
                      number.format(score),
                      style: Theme.of(context).textTheme.headlineMedium,
                    ),
                    const SizedBox(height: 10),
                    LinearProgressIndicator(
                      value: score,
                      minHeight: 9,
                      borderRadius: BorderRadius.circular(10),
                    ),
                    const SizedBox(height: 14),
                    AppStatusChip(
                      context.t(eligible ? 'ux.ready' : 'ux.notReady'),
                      tone: eligible ? StatusTone.good : StatusTone.warning,
                    ),
                    if (advised != null) ...[
                      const SizedBox(height: 10),
                      Text(
                        context.t('ux.adviceDate', {
                          'value': DateFormat.yMMMd(locale).format(advised),
                        }),
                      ),
                    ],
                  ],
                ),
              ),
              const SizedBox(height: 22),
              SectionHeader(context.t('ux.weakTopics')),
              for (final item in ready['toStrengthen'] as List<dynamic>)
                ListTile(
                  leading: const Icon(Icons.flag_outlined),
                  title: Text(item.toString()),
                ),
              const SizedBox(height: 22),
              SectionHeader(context.t('ux.mockHistory')),
              if (history.isEmpty) EmptyState(context.t('ux.noData')),
              for (final e in history)
                Card(
                  child: ListTile(
                    leading: const Icon(Icons.assignment_outlined),
                    title: Text(
                      d.time.date(
                        DateTime.parse(e['startedAt'] as String),
                        locale,
                      ),
                    ),
                    trailing: AppStatusChip(
                      e['scorePercent'] is num
                          ? number.format((e['scorePercent'] as num) / 100)
                          : context.t('ux.notSubmitted'),
                      tone: e['passed'] == true
                          ? StatusTone.good
                          : StatusTone.neutral,
                    ),
                  ),
                ),
            ],
          );
        },
      ),
    );
  }
}
