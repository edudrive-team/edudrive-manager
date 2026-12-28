import 'dart:convert';

import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/audit.dart';
import '../state/audit_log_controller.dart';

/// Administrateur : journal d'audit en lecture seule, filtrable par module, action, période et entité.
class AuditLogPage extends StatefulWidget {
  const AuditLogPage({super.key, this.initial = const AuditFilter()});

  /// Filtre de départ (ex. les traces d'un élève, ouvert depuis sa fiche).
  final AuditFilter initial;

  @override
  State<AuditLogPage> createState() => _AuditLogPageState();
}

class _AuditLogPageState extends State<AuditLogPage> {
  AuditLogController? controller;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    controller ??= AuditLogController(M1Scope.of(context).auditLog, initial: widget.initial)..start();
  }

  @override
  void dispose() {
    controller?.dispose();
    super.dispose();
  }

  Future<void> _pickDates() async {
    final c = controller!, f = c.filter;
    final now = DateTime.now();
    final range = await showDateRangePicker(
      context: context,
      firstDate: DateTime(now.year - 5),
      lastDate: now,
      initialDateRange: f.from != null && f.to != null ? DateTimeRange(start: f.from!, end: f.to!) : null,
    );
    if (range == null) return;
    // Fin incluse : jusqu'à la fin de la journée choisie.
    c.apply(changeFilter(f, from: range.start, to: range.end.add(const Duration(days: 1)).subtract(const Duration(milliseconds: 1))));
  }

  @override
  Widget build(BuildContext context) {
    final c = controller!;
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) {
        final f = c.filter, facets = c.facets;
        return Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
              child: Wrap(
                spacing: 12,
                runSpacing: 8,
                crossAxisAlignment: WrapCrossAlignment.center,
                children: [
                  _FacetMenu(
                    label: context.t('m1.audit.module'),
                    value: f.module,
                    values: facets?.modules ?? const [],
                    onChanged: (v) => c.apply(changeFilter(f, module: v, clearModule: v == null)),
                  ),
                  _FacetMenu(
                    label: context.t('m1.audit.action'),
                    value: f.action,
                    values: facets?.actions ?? const [],
                    onChanged: (v) => c.apply(changeFilter(f, action: v, clearAction: v == null)),
                  ),
                  ActionChip(
                    avatar: const Icon(Icons.date_range, size: 18),
                    label: Text(f.from == null || f.to == null
                        ? context.t('m1.audit.period')
                        : '${formatDate(f.from!)} → ${formatDate(f.to!)}'),
                    onPressed: _pickDates,
                  ),
                  if (f.from != null)
                    IconButton(
                      tooltip: context.t('m1.audit.allDates'),
                      icon: const Icon(Icons.close),
                      onPressed: () => c.apply(changeFilter(f, clearDates: true)),
                    ),
                  if (f.entityId != null)
                    InputChip(
                      label: Text(context.t('m1.audit.entity', {'value': [f.entityType, f.entityId].whereType<String>().join(' ')})),
                      onDeleted: () => c.apply(changeFilter(f, clearEntity: true)),
                      deleteButtonTooltipMessage: context.t('m1.audit.removeFilter'),
                    ),
                ],
              ),
            ),
            if (!c.loading && c.error == null)
              Padding(
                padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 4),
                child: Text(context.t(c.total <= 1 ? 'm1.audit.countOne' : 'm1.audit.countMany', {'value': '${c.total}'}),
                    style: Theme.of(context).textTheme.labelLarge),
              ),
            Expanded(child: _results(c)),
          ],
        );
      },
    );
  }

  Widget _results(AuditLogController c) {
    if (c.loading) return Center(child: CircularProgressIndicator(semanticsLabel: context.t('m1.loading')));
    if (c.error != null && c.items.isEmpty) return FailureView(error: c.error!, onRetry: c.reload);
    if (c.items.isEmpty) {
      return EmptyView(context.t(c.filtered ? 'm1.audit.emptyFiltered' : 'm1.audit.empty'), icon: Icons.manage_search);
    }
    return RefreshIndicator(
      onRefresh: c.reload,
      child: NotificationListener<ScrollNotification>(
        onNotification: (n) {
          if (n.metrics.extentAfter < 200) c.loadMore();
          return false;
        },
        child: ListView.builder(
          itemCount: c.items.length + (c.hasMore || c.error != null ? 1 : 0),
          itemBuilder: (context, i) {
            if (i == c.items.length) {
              return c.error != null
                  ? Center(child: TextButton(onPressed: c.loadMore, child: Text(failureMessage(context, c.error))))
                  : const Padding(padding: EdgeInsets.all(16), child: Center(child: CircularProgressIndicator()));
            }
            return _AuditTile(record: c.items[i]);
          },
        ),
      ),
    );
  }
}

class _FacetMenu extends StatelessWidget {
  const _FacetMenu({required this.label, required this.value, required this.values, required this.onChanged});
  final String label;
  final String? value;
  final List<String> values;
  final ValueChanged<String?> onChanged;

  @override
  Widget build(BuildContext context) => DropdownMenu<String?>(
        key: ValueKey('facet-$label-$value'),
        label: Text(label),
        initialSelection: value,
        enabled: values.isNotEmpty,
        width: 220,
        onSelected: onChanged,
        dropdownMenuEntries: [
          DropdownMenuEntry<String?>(value: null, label: context.t('m1.audit.all')),
          for (final v in values) DropdownMenuEntry<String?>(value: v, label: v),
        ],
      );
}

class _AuditTile extends StatelessWidget {
  const _AuditTile({required this.record});
  final AuditRecord record;

  static String _pretty(Object? value) =>
      value is String ? value : const JsonEncoder.withIndent('  ').convert(value);

  @override
  Widget build(BuildContext context) {
    final r = record, theme = Theme.of(context);
    final actor = r.actor == null
        ? context.t('m1.audit.system')
        : [r.actor!.name ?? r.actor!.email ?? r.actor!.id, if (r.actor!.role != null) '(${r.actor!.role})'].join(' ');
    return ExpansionTile(
      key: ValueKey('audit-${r.id}'),
      leading: const Icon(Icons.history_edu_outlined),
      title: Text('${r.action} · ${r.module}'),
      subtitle: Text('${formatDateTime(r.occurredAt)} · $actor${r.actorIp == null ? '' : ' · ${r.actorIp}'}'),
      expandedCrossAxisAlignment: CrossAxisAlignment.start,
      childrenPadding: const EdgeInsets.fromLTRB(16, 0, 16, 16),
      children: [
        if (r.entityType != null || r.entityId != null)
          Text(context.t('m1.audit.entityLine', {'value': [r.entityType, r.entityId].whereType<String>().join(' ')})),
        for (final (label, value) in [(context.t('m1.audit.before'), r.oldValues), (context.t('m1.audit.after'), r.newValues)])
          if (value != null) ...[
            const SizedBox(height: 8),
            Text(label, style: theme.textTheme.labelLarge),
            Container(
              width: double.infinity,
              padding: const EdgeInsets.all(8),
              decoration: BoxDecoration(
                color: theme.colorScheme.surfaceContainerHighest,
                borderRadius: BorderRadius.circular(8),
              ),
              child: SelectableText(_pretty(value), style: const TextStyle(fontFamily: 'monospace', fontSize: 12)),
            ),
          ],
      ],
    );
  }
}
