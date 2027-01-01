import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'charts_page.dart';
import '../../data/pdf_opener.dart';
import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/app_components.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../data/datasources/pedagogy_remote.dart';

class LearningBookPage extends StatelessWidget {
  const LearningBookPage({super.key, required this.studentId});
  final String studentId;

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    final locale = Localizations.localeOf(context).languageCode;
    return AppScaffold(
      title: Text(context.t('ux.learningBook')),
      body: AsyncPanel<LearningBook>(
        identity: studentId,
        load: () => PedagogyRemote(d.api).book(studentId),
        builder: (book) => ListView(
          padding: const EdgeInsets.all(20),
          children: [
            AppCard(
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  SectionHeader(context.t('ux.globalMastery')),
                  Text(
                    NumberFormat.percentPattern(locale).format(book.mastery),
                    style: Theme.of(context).textTheme.headlineMedium,
                  ),
                  const SizedBox(height: 10),
                  LinearProgressIndicator(
                    value: book.mastery,
                    minHeight: 9,
                    borderRadius: BorderRadius.circular(12),
                  ),
                  const SizedBox(height: 16),
                  Wrap(
                    spacing: 8,
                    runSpacing: 8,
                    children: [
                      FilledButton.tonalIcon(
                        onPressed: () => Navigator.push(
                          context,
                          MaterialPageRoute<void>(
                            builder: (_) => ChartsPage(studentId: studentId),
                          ),
                        ),
                        icon: const Icon(Icons.insights_outlined),
                        label: Text(context.t('ux.graphs')),
                      ),
                      OutlinedButton.icon(
                        icon: const Icon(Icons.picture_as_pdf_outlined),
                        label: Text(context.t('ux.bookPdf')),
                        onPressed: () async {
                          try {
                            await openPdf(
                              d.api,
                              '/api/v1/pedagogy/students/$studentId/book.pdf',
                              'livret.pdf',
                            );
                          } catch (_) {
                            if (context.mounted) {
                              ScaffoldMessenger.of(context).showSnackBar(
                                SnackBar(
                                  content: Text(context.t('ux.downloadError')),
                                ),
                              );
                            }
                          }
                        },
                      ),
                    ],
                  ),
                ],
              ),
            ),
            const SizedBox(height: 24),
            SectionHeader(context.t('ux.weakTopics')),
            if (book.weak.isEmpty) EmptyState(context.t('ux.noWeak')),
            if (book.weak.isNotEmpty)
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final item in book.weak)
                    AppStatusChip(item.toString(), tone: StatusTone.warning),
                ],
              ),
            const SizedBox(height: 24),
            SectionHeader(context.t('past')),
            if (book.history.isEmpty) EmptyState(context.t('ux.noAssessments')),
            for (final a in book.history)
              Card(
                child: ExpansionTile(
                  leading: const Icon(Icons.event_note_outlined),
                  title: Text(
                    context.t('ux.sessionOn', {
                      'value': d.time.date(
                        DateTime.parse(a['createdAt'] as String),
                        locale,
                      ),
                    }),
                  ),
                  subtitle: Text(a['comment'] as String? ?? ''),
                  children: [
                    for (final i in a['items'] as List<dynamic>)
                      ListTile(
                        title: Text(
                          book.labels[i['competencyId']] ??
                              context.t('unknownName'),
                        ),
                        subtitle: Text(i['comment'] as String? ?? ''),
                        trailing: AppStatusChip('${i['level']} / 4'),
                      ),
                  ],
                ),
              ),
          ],
        ),
      ),
    );
  }
}
