import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';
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
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Forfait attribué.')));
    }
  }

  Future<void> _extend() async {
    final c = controller!;
    final done = await showDialog<bool>(
      context: context,
      builder: (_) => _ExtendDialog(controller: c, today: widget.clock()),
    );
    if (done == true && mounted) {
      ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Forfait prolongé.')));
    }
  }

  Future<void> _adjust() async {
    final c = controller!;
    final done = await showDialog<bool>(context: context, builder: (_) => _AdjustDialog(controller: c));
    if (done == true) {
      if (mounted) ScaffoldMessenger.of(context).showSnackBar(const SnackBar(content: Text('Ajustement enregistré.')));
    } else {
      c.cancelAdjustment();
    }
  }

  @override
  Widget build(BuildContext context) {
    final c = controller!;
    return ListenableBuilder(
      listenable: c,
      builder: (context, _) {
        if (c.loading && c.student == null) return const Center(child: CircularProgressIndicator(semanticsLabel: 'Chargement'));
        if (c.error != null && !c.loading) return FailureView(error: c.error!, onRetry: c.load);
        final latest = c.latest, theme = Theme.of(context);
        return RefreshIndicator(
          onRefresh: c.load,
          child: ListView(
            padding: const EdgeInsets.all(16),
            children: [
              if (c.student != null)
                Text('${c.student!.fullName} · permis ${c.student!.licenseCategory}', style: theme.textTheme.titleLarge),
              const SizedBox(height: 12),
              if (latest == null)
                const EmptyView('Aucun forfait attribué à cet élève.', icon: Icons.card_membership_outlined)
              else ...[
                PackageAlerts(package: latest, forStudent: false),
                PackageSummary(package: latest, today: widget.clock()),
              ],
              const SizedBox(height: 12),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  if (c.canAssign)
                    FilledButton.icon(
                      onPressed: c.busy ? null : _assign,
                      icon: const Icon(Icons.add_card_outlined),
                      label: const Text('Attribuer un forfait'),
                    ),
                  if (c.canAdjust)
                    OutlinedButton.icon(
                      onPressed: c.busy ? null : _adjust,
                      icon: const Icon(Icons.tune),
                      label: const Text('Ajuster le solde'),
                    ),
                  if (c.canExtend)
                    OutlinedButton.icon(
                      onPressed: c.busy ? null : _extend,
                      icon: const Icon(Icons.event_repeat),
                      label: const Text('Prolonger'),
                    ),
                ],
              ),
              if (latest != null) ...[
                const SizedBox(height: 24),
                Text('Registre du forfait', style: theme.textTheme.titleMedium),
                LedgerList(entries: c.ledger),
              ],
              if (c.previous.isNotEmpty) ...[
                const SizedBox(height: 24),
                Text('Forfaits précédents', style: theme.textTheme.titleMedium),
                for (final p in c.previous)
                  ListTile(
                    leading: const Icon(Icons.history),
                    title: Text(p.offerName),
                    subtitle: Text(
                      '${formatDate(p.startsOn)} → ${formatDate(p.expiresOn)} · '
                      '${formatMinutes(p.consumedMinutes)} consommées sur ${formatMinutes(p.totalMinutes)}',
                    ),
                    trailing: Text(packageStatusLabel(p.status)),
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
    // Offres de la catégorie de l'élève en premier.
    return [...list]..sort((a, b) => (a.licenseCategory == widget.category ? 0 : 1) - (b.licenseCategory == widget.category ? 0 : 1));
  });
  String? offerId;
  late DateTime startsOn = DateUtils.dateOnly(widget.today);
  String? error;

  Future<void> submit() async {
    if (offerId == null) return setState(() => error = 'Choisissez une offre.');
    setState(() => error = null);
    try {
      if (await widget.controller.assign(offerId: offerId!, startsOn: startsOn) && mounted) Navigator.pop(context, true);
    } catch (e) {
      if (mounted) setState(() => error = failureMessage(e));
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) {
          final busy = widget.controller.busy;
          return AlertDialog(
            title: const Text('Attribuer un forfait'),
            content: FutureBuilder<List<PackageOffer>>(
              future: offers,
              builder: (context, snapshot) {
                if (snapshot.hasError) return Text(failureMessage(snapshot.error));
                if (!snapshot.hasData) return const SizedBox(height: 80, child: Center(child: CircularProgressIndicator()));
                if (snapshot.data!.isEmpty) return const Text('Aucune offre active au catalogue.');
                return Column(
                  mainAxisSize: MainAxisSize.min,
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    DropdownButtonFormField<String>(
                      initialValue: offerId,
                      isExpanded: true,
                      decoration: const InputDecoration(labelText: 'Offre'),
                      items: [
                        for (final o in snapshot.data!)
                          DropdownMenuItem(
                            value: o.id,
                            child: Text(
                              '${o.name} · permis ${o.licenseCategory} · ${formatMinutes(o.drivingMinutes)} · ${o.validityDays} j',
                              overflow: TextOverflow.ellipsis,
                            ),
                          ),
                      ],
                      onChanged: busy ? null : (v) => setState(() => offerId = v),
                    ),
                    const SizedBox(height: 12),
                    ListTile(
                      contentPadding: EdgeInsets.zero,
                      leading: const Icon(Icons.event_outlined),
                      title: Text('Début le ${formatDate(startsOn)}'),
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
                        child: const Text('Changer'),
                      ),
                    ),
                    if (error != null) Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                  ],
                );
              },
            ),
            actions: [
              TextButton(onPressed: busy ? null : () => Navigator.pop(context, false), child: const Text('Annuler')),
              FilledButton(onPressed: busy ? null : submit, child: const Text('Attribuer')),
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
      if (mounted) setState(() => error = failureMessage(e));
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) {
          final busy = widget.controller.busy;
          return AlertDialog(
            title: const Text('Prolonger le forfait'),
            content: Form(
              key: form,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text('Expiration actuelle : ${formatDate(current)}'),
                  ListTile(
                    contentPadding: EdgeInsets.zero,
                    leading: const Icon(Icons.event_available_outlined),
                    title: Text('Nouvelle expiration : ${formatDate(newExpiresOn)}', key: const Key('new-expiry')),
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
                      child: const Text('Changer'),
                    ),
                  ),
                  TextFormField(
                    controller: reason,
                    readOnly: busy,
                    maxLength: 500,
                    maxLines: 2,
                    decoration: const InputDecoration(labelText: 'Motif (tracé dans le journal d’audit)'),
                    validator: (v) => (v ?? '').trim().length < 3 ? 'Motif obligatoire (3 caractères minimum).' : null,
                  ),
                  if (error != null) Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                ],
              ),
            ),
            actions: [
              TextButton(onPressed: busy ? null : () => Navigator.pop(context, false), child: const Text('Annuler')),
              FilledButton(onPressed: busy ? null : submit, child: const Text('Prolonger')),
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
      if (mounted) setState(() => error = failureMessage(e));
    }
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: widget.controller,
        builder: (context, _) {
          final busy = widget.controller.busy;
          final available = widget.controller.latest?.availableMinutes ?? 0;
          return AlertDialog(
            title: const Text('Ajuster le solde'),
            content: Form(
              key: form,
              child: Column(
                mainAxisSize: MainAxisSize.min,
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  Text('Disponible : ${formatMinutes(available)}'),
                  const SizedBox(height: 12),
                  SegmentedButton<bool>(
                    segments: const [
                      ButtonSegment(value: true, label: Text('Créditer'), icon: Icon(Icons.add)),
                      ButtonSegment(value: false, label: Text('Retirer'), icon: Icon(Icons.remove)),
                    ],
                    selected: {credit},
                    onSelectionChanged: busy ? null : (v) => setState(() => credit = v.first),
                  ),
                  TextFormField(
                    controller: minutes,
                    readOnly: busy,
                    keyboardType: TextInputType.number,
                    inputFormatters: [FilteringTextInputFormatter.digitsOnly],
                    decoration: const InputDecoration(labelText: 'Minutes', suffixText: 'min'),
                    validator: (v) => (int.tryParse(v ?? '') ?? 0) <= 0 ? 'Nombre de minutes positif.' : null,
                  ),
                  TextFormField(
                    controller: reason,
                    readOnly: busy,
                    maxLength: 500,
                    maxLines: 2,
                    decoration: const InputDecoration(labelText: 'Motif (tracé dans le journal d’audit)'),
                    validator: (v) => (v ?? '').trim().length < 3 ? 'Motif obligatoire (3 caractères minimum).' : null,
                  ),
                  if (error != null) Text(error!, style: TextStyle(color: Theme.of(context).colorScheme.error)),
                ],
              ),
            ),
            actions: [
              TextButton(onPressed: busy ? null : () => Navigator.pop(context, false), child: const Text('Annuler')),
              FilledButton(
                onPressed: busy ? null : submit,
                child: busy
                    ? const SizedBox.square(dimension: 18, child: CircularProgressIndicator(strokeWidth: 2))
                    : Text(error == null ? 'Enregistrer' : 'Réessayer'),
              ),
            ],
          );
        },
      );
}
