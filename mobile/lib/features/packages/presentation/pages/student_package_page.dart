import 'dart:math' show max;

import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/admin_permission.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';
import '../../domain/usecases/package_usecases.dart' show maxMinutes, maxReasonLength;
import '../state/student_package_controller.dart';
import '../widgets/ledger_list.dart';
import '../widgets/package_summary.dart';

/// Secrétariat et admin : forfait d'un élève, attribution d'une offre et ajustement motivé.
class StudentPackagePage extends StatefulWidget {
  const StudentPackagePage({super.key, required this.studentId, this.clock = DateTime.now});
  final String studentId;
  final DateTime Function() clock;

  @override
  State<StudentPackagePage> createState() => _StudentPackagePageState();
}

class _StudentPackagePageState extends State<StudentPackagePage> {
  StudentPackageController? controller;

  @override
  void didChangeDependencies() {
    super.didChangeDependencies();
    if (controller != null) return;
    final d = M1Scope.of(context);
    controller = StudentPackageController(
      studentId: widget.studentId,
      getStudent: d.getStudent,
      packages: d.studentPackages,
      assign: d.assignPackage,
      adjust: d.adjustPackage,
      extend: d.extendPackage,
    )..load();
  }

  @override
  void dispose() {
    controller?.dispose();
    super.dispose();
  }

  Future<void> _assign() async {
    final c = controller!, d = M1Scope.of(context);
    final done = await showDialog<bool>(
      context: context,
      builder: (_) => _AssignDialog(controller: c, offers: d.offers.call, category: c.student?.licenseCategory, today: widget.clock()),
    );
    if (done == true && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t('m1.sp.assigned'))));
    }
  }

  Future<void> _extend() async {
    final c = controller!;
    final done = await showDialog<bool>(
      context: context,
      builder: (_) => _ExtendDialog(controller: c, today: widget.clock()),
    );
    if (done == true && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t('m1.sp.extended'))));
    }
  }

  Future<void> _adjust() async {
    final c = controller!;
    final done = await showDialog<bool>(context: context, builder: (_) => _AdjustDialog(controller: c));
    if (done == true) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(context.t('m1.sp.adjusted'))));
    } else {
      c.cancelAdjustment();
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = controller!, editable = M1Scope.of(context).can(AdminPermission.packageAdjust);
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) {
        if (c.loading && c.student == null) return Center(child: CircularProgressIndicator(semanticsLabel: context.t('m1.loading')));
        if (c.error != null && !c.loading) return FailureView(error: c.error!, onRetry: c.load);
        final latest = c.latest, theme = Theme.of(context);
        return RefreshIndicator(
          onRefresh: c.load,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              if (c.student != null)
                Text(context.t('m1.sp.header', {'name': c.student!.fullName, 'category': c.student!.licenseCategory}),
                    style: theme.textTheme.titleLarge),
              const SizedBox(height: 12),
              if (latest == null)
                EmptyView(context.t('m1.sp.none'), icon: Icons.card_membership_outlined)
              else ...[
                PackageAlerts(package: latest, forStudent: false),
                PackageSummary(package: latest, today: widget.clock()),
              ],
              const SizedBox(height: 12),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (editable && c.canAssign)
                    FilledButton.icon(
                      onPressed: c.busy ? null : _assign,
                      icon: const Icon(Icons.add_card_outlined),
                      label: Text(context.t('m1.sp.assign')),
                    ),
                  if (editable && c.canAdjust)
                    OutlinedButton.icon(
                      onPressed: c.busy ? null : _adjust,
                      icon: const Icon(Icons.tune),
                      label: Text(context.t('m1.sp.adjust')),
                    ),
                  if (editable && c.canExtend)
                    OutlinedButton.icon(
                      onPressed: c.busy ? null : _extend,
                      icon: const Icon(Icons.event_repeat),
                      label: Text(context.t('m1.sp.extend')),
                    ),
                ],
              ),
              if (latest != null) ...[
                const SizedBox(height: 24),
                Text(context.t('m1.sp.ledger'), style: theme.textTheme.titleMedium),
                LedgerList(entries: c.ledger),
              ],
              if (c.previous.isNotEmpty) ...[
                const SizedBox(height: 24),
                Text(context.t('m1.sp.previous'), style: theme.textTheme.titleMedium),
                for (final p in c.previous)
                  ListTile(
                    leading: const Icon(Icons.history),
                    title: Text(p.offerName),
                    subtitle: Text(context.t('m1.sp.previousLine', {
                      'start': formatDate(p.startsOn),
                      'end': formatDate(p.expiresOn),
                      'consumed': context.minutes(p.consumedMinutes),
                      'total': context.minutes(p.totalMinutes),
                    })),
                    trailing: Text(packageStatusLabel(context, p.status)),
                  ),
              ],
            ],
          ),
        );
      },
    );
  }
}

class _AssignDialog extends StatefulWidget {
  const _AssignDialog({required this.controller, required this.offers, required this.category, required this.today});
  final StudentPackageController controller;
  final Future<List<PackageOffer>> Function({bool activeOnly}) offers;
  final String? category;
  final DateTime today;

  @override
  State<_AssignDialog> createState() => _AssignDialogState();
}

class _AssignDialogState extends State<_AssignDialog> {
  late final Future<List<PackageOffer>> offers = widget.offers(activeOnly: true).then((list) {
    // Le serveur refuse une offre d'une autre catégorie que celle de l'élève.
    return [
      for (final o in list)
        if (widget.category == null || o.licenseCategory == widget.category) o,
    ];
  });
  String? offerId;
  late DateTime startsOn = DateUtils.dateOnly(widget.today);
  String? error;

  Future<void> submit() async {
    if (offerId == null) return setState(() => error = context.t('m1.sp.chooseOffer'));
    setState(() => error = null);
    try {
      if (await widget.controller.assign(offerId: offerId!, startsOn: startsOn) && mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() => error = failureMessage(context, e));
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) {
          final busy = widget.controller.busy;
          return AlertDialog(
            title: Text(context.t('m1.sp.assign')),
            content: FutureBuilder<List<PackageOffer>>(
              future: offers,
              builder: (context, snapshot) {
                if (snapshot.hasError) return Text(failureMessage(context, snapshot.error));
                if (!snapshot.hasData) return const SizedBox(height: 80, child: Center(child: CircularProgressIndicator()));
                if (snapshot.data!.isEmpty) return Text(context.t('m1.sp.noOffer'));
                return Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    DropdownButtonFormField<String>(
                      initialValue: offerId,
                      isExpanded: true,
                      decoration: InputDecoration(label: FittedLabel(context.t('m1.sp.offer'))),
                      items: [
                        for (final o in snapshot.data!)
                          DropdownMenuItem(
                            value: o.id,
                            child: FittedLabel(
                              context.t('m1.sp.offerLine', {
                                'name': o.name,
                                'category': o.licenseCategory,
                                'minutes': context.minutes(o.drivingMinutes),
                                'days': '${o.validityDays}',
                              }),
                            ),
                          ),
                      ],
                      onChanged: busy ? null : (v) => setState(() => offerId = v),
                    ),
                    const SizedBox(height: 12),
                    ListTile(
                      contentPadding: EdgeInsets.zero,
                      leading: const Icon(Icons.event_outlined),
                      title: Text(context.t('m1.sp.startsOn', {'date': formatDate(startsOn)})),
                      trailing: TextButton(
                        onPressed: busy
                            ? null
                            : () async {
                                final picked = await showDatePicker(
                                  context: context,
                                  initialDate: startsOn,
                                  firstDate: DateUtils.dateOnly(widget.today),
                                  lastDate: DateUtils.dateOnly(widget.today).add(const Duration(days: 365)),
                                );
                                if (picked != null) setState(() => startsOn = picked);
                              },
                        child: Text(context.t('m1.change')),
                      ),
                    ),
                    if (error != null) Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                  ],
                );
              },
            ),
            actions: [
              TextButton(onPressed: busy ? null : () => Navigator.pop(context, false), child: Text(context.t('m1.cancel'))),
              FilledButton(onPressed: busy ? null : submit, child: Text(context.t('m1.sp.assignAction'))),
            ],
          );
        },
      );
}

class _ExtendDialog extends StatefulWidget {
  const _ExtendDialog({required this.controller, required this.today});
  final StudentPackageController controller;
  final DateTime today;

  @override
  State<_ExtendDialog> createState() => _ExtendDialogState();
}

class _ExtendDialogState extends State<_ExtendDialog> {
  final form = GlobalKey<FormState>();
  final reason = TextEditingController();
  late final DateTime current = widget.controller.latest!.expiresOn;

  /// Au moins le lendemain de l'expiration actuelle, et pas dans le passé.
  late final DateTime earliest = () {
    final next = DateUtils.dateOnly(current).add(const Duration(days: 1));
    final today = DateUtils.dateOnly(widget.today);
    return next.isBefore(today) ? today : next;
  }();
  late DateTime newExpiresOn = earliest.add(const Duration(days: 29));
  String? error;

  @override
  void dispose() {
    reason.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    setState(() => error = null);
    try {
      if (await widget.controller.extend(newExpiresOn: newExpiresOn, reason: reason.text) && mounted) {
        Navigator.pop(context, true);
      }
    } catch (e) {
      if (mounted) setState(() => error = failureMessage(context, e));
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) {
          final busy = widget.controller.busy;
          return AlertDialog(
            title: Text(context.t('m1.sp.extendTitle')),
            content: Form(
              key: form,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(context.t('m1.sp.currentExpiry', {'date': formatDate(current)})),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    leading: const Icon(Icons.event_available_outlined),
                    title: Text(context.t('m1.sp.newExpiry', {'date': formatDate(newExpiresOn)}), key: const Key('new-expiry')),
                    trailing: TextButton(
                      onPressed: busy
                          ? null
                          : () async {
                              final picked = await showDatePicker(
                                context: context,
                                initialDate: newExpiresOn,
                                firstDate: earliest,
                                lastDate: earliest.add(const Duration(days: 730)),
                              );
                              if (picked != null) setState(() => newExpiresOn = picked);
                            },
                      child: Text(context.t('m1.change')),
                    ),
                  ),
                  TextFormField(
                    controller: reason,
                    readOnly: busy,
                    maxLength: maxReasonLength,
                    maxLines: 2,
                    decoration: InputDecoration(label: FittedLabel(context.t('m1.sp.reasonAudit'))),
                    validator: (v) => (v ?? '').trim().length < 3 ? context.t('m1.error.reasonMin') : null,
                  ),
                  if (error != null) Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                ],
              ),
            ),
            actions: [
              TextButton(onPressed: busy ? null : () => Navigator.pop(context, false), child: Text(context.t('m1.cancel'))),
              FilledButton(onPressed: busy ? null : submit, child: Text(context.t('m1.sp.extend'))),
            ],
          );
        },
      );
}

class _AdjustDialog extends StatefulWidget {
  const _AdjustDialog({required this.controller});
  final StudentPackageController controller;

  @override
  State<_AdjustDialog> createState() => _AdjustDialogState();
}

class _AdjustDialogState extends State<_AdjustDialog> {
  final form = GlobalKey<FormState>();
  final minutes = TextEditingController(), reason = TextEditingController();
  bool credit = true;
  String? error;

  @override
  void dispose() {
    minutes.dispose();
    reason.dispose();
    super.dispose();
  }

  Future<void> submit() async {
    if (!form.currentState!.validate()) return;
    final value = int.parse(minutes.text) * (credit ? 1 : -1);
    setState(() => error = null);
    try {
      if (await widget.controller.adjust(minutes: value, reason: reason.text) && mounted) Navigator.pop(context, true);
    } catch (e) {
      // Saisie conservée : un nouvel essai identique reprend la même clé d'idempotence.
      if (mounted) setState(() => error = failureMessage(context, e));
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) {
          final busy = widget.controller.busy;
          final available = widget.controller.latest?.availableMinutes ?? 0;
          return AlertDialog(
            title: Text(context.t('m1.sp.adjust')),
            content: Form(
              key: form,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text(context.t('m1.sp.availableLine', {'value': context.minutes(available)})),
                  const SizedBox(height: 12),
                  SegmentedButton<bool>(
                    segments: [
                      ButtonSegment(value: true, label: Text(context.t('m1.sp.credit')), icon: const Icon(Icons.add)),
                      ButtonSegment(value: false, label: Text(context.t('m1.sp.debit')), icon: const Icon(Icons.remove)),
                    ],
                    selected: {credit},
                    onSelectionChanged: busy ? null : (v) => setState(() => credit = v.first),
                  ),
                  TextFormField(
                    controller: minutes,
                    readOnly: busy,
                    keyboardType: TextInputType.number,
                    inputFormatters: [FilteringTextInputFormatter.digitsOnly, LengthLimitingTextInputFormatter(5)],
                    decoration: InputDecoration(
                      label: FittedLabel(context.t('m1.sp.minutes')),
                      suffixText: context.t('m1.unit.min'),
                      errorMaxLines: 3,
                    ),
                    validator: (v) {
                      final n = int.tryParse(v ?? '') ?? 0;
                      if (n <= 0) return context.t('m1.sp.minutesPositive');
                      if (n > maxMinutes) return context.t('m1.error.number', {'min': '1', 'max': '$maxMinutes'});
                      // Le serveur refuse de retirer plus que le disponible.
                      return !credit && n > available
                          ? context.t('m1.sp.debitTooLarge', {'value': context.minutes(max(0, available))})
                          : null;
                    },
                  ),
                  TextFormField(
                    controller: reason,
                    readOnly: busy,
                    maxLength: maxReasonLength,
                    maxLines: 2,
                    decoration: InputDecoration(label: FittedLabel(context.t('m1.sp.reasonAudit'))),
                    validator: (v) => (v ?? '').trim().length < 3 ? context.t('m1.error.reasonMin') : null,
                  ),
                  if (error != null) Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                ],
              ),
            ),
            actions: [
              TextButton(onPressed: busy ? null : () => Navigator.pop(context, false), child: Text(context.t('m1.cancel'))),
              FilledButton(
                onPressed: busy ? null : submit,
                child: busy
                    ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                    : Text(context.t(error == null ? 'm1.save' : 'm1.retry')),
              ),
            ],
          );
        },
      );
}
