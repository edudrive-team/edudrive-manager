import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/presentation/state/auth_form_controller.dart';
import '../../../auth/presentation/widgets/auth_form.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/package_entities.dart';
import '../../domain/usecases/package_usecases.dart'
    show maxMinutes, maxOfferMockExams, maxOfferNameLength, maxOfferValidityDays, minOfferMinutes;

/// Administrateur : création ([offerId] null) ou modification d'une offre du catalogue (§3.4.2).
class OfferFormPage extends StatelessWidget {
  const OfferFormPage({super.key, this.offerId});
  final String? offerId;

  @override
  Widget build(BuildContext context) {
    final id = offerId;
    if (id == null) return const _OfferForm();
    final offers = M1Scope.of(context).offers;
    return M1AsyncView<PackageOffer>(
      identity: id,
      load: () => offers.byId(id),
      builder: (context, offer, _) => _OfferForm(key: ValueKey(offer.id), offer: offer),
    );
  }
}

class _OfferForm extends StatefulWidget {
  const _OfferForm({super.key, this.offer});
  final PackageOffer? offer;

  @override
  State<_OfferForm> createState() => _OfferFormState();
}

class _OfferFormState extends State<_OfferForm> {
  final controller = AuthFormController();
  final form = GlobalKey<FormState>();

  /// L'API compte en minutes : une offre de 1 h 30 garde ses minutes.
  late final name = TextEditingController(text: widget.offer?.name),
      hours = TextEditingController(text: _text(widget.offer, (o) => o.drivingMinutes ~/ 60)),
      minutes = TextEditingController(text: _text(widget.offer, (o) => o.drivingMinutes % 60) ?? '0'),
      mockExams = TextEditingController(text: _text(widget.offer, (o) => o.mockExams)),
      validity = TextEditingController(text: _text(widget.offer, (o) => o.validityDays));
  late String? category = widget.offer?.licenseCategory;
  late bool active = widget.offer?.active ?? true;

  static String? _text(PackageOffer? offer, int Function(PackageOffer o) value) =>
      offer == null ? null : '${value(offer)}';

  @override
  void dispose() {
    controller.dispose();
    for (final c in [name, hours, minutes, mockExams, validity]) {
      c.dispose();
    }
    super.dispose();
  }

  String? _duration(int extraMinutes) {
    final h = int.tryParse(hours.text);
    if (h == null) return null; // déjà signalé sous les heures
    final total = h * 60 + extraMinutes;
    return total < minOfferMinutes || total > maxMinutes
        ? context.t('m1.offer.durationRange', {
            'min': context.minutes(minOfferMinutes),
            'max': context.minutes(maxMinutes),
          })
        : null;
  }

  Future<void> submit() async {
    if (!form.currentState!.validate() || category == null) return;
    final save = M1Scope.of(context).saveOffer;
    final ok = await controller.run(() => save(
          OfferDraft(
            name: name.text.trim(),
            licenseCategory: category!,
            drivingMinutes: int.parse(hours.text) * 60 + int.parse(minutes.text),
            mockExams: int.parse(mockExams.text),
            validityDays: int.parse(validity.text),
            active: active,
          ),
          offerId: widget.offer?.id,
        ));
    if (!ok || !mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(content: Text(context.t(widget.offer == null ? 'm1.offer.created' : 'm1.saved'))),
    );
    Navigator.pop(context);
  }

  @override
  Widget build(BuildContext context) => ListenableBuilder(
        listenable: controller,
        builder: (context, _) {
          final idle = !controller.busy, editing = widget.offer != null;
          return Form(
            key: form,
            // Pas de ListView : Form.validate ignorerait les champs sortis de l'écran.
            child: SingleChildScrollView(
              padding: const EdgeInsets.all(20),
              child: Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  if (editing) ...[Text(context.t('m1.offer.editNote')), const SizedBox(height: 16)],
                  TextFormField(
                    controller: name,
                    readOnly: !idle,
                    maxLength: maxOfferNameLength,
                    decoration: InputDecoration(label: FittedLabel(context.t('m1.offer.name'))),
                    validator: requiredField(context),
                  ),
                  LicenseCategoryField(
                    fieldKey: const Key('offer-category'),
                    load: M1Scope.of(context).offeredCategories.call,
                    value: category,
                    decoration: InputDecoration(label: FittedLabel(context.t('m1.create.category'))),
                    onChanged: idle ? (v) => setState(() => category = v) : null,
                  ),
                  const SizedBox(height: 12),
                  Row(
                    crossAxisAlignment: CrossAxisAlignment.start,
                    children: [
                      Expanded(
                        child: NumberField(
                          controller: hours,
                          label: context.t('m1.offer.hours'),
                          enabled: idle,
                          max: maxMinutes ~/ 60,
                        ),
                      ),
                      const SizedBox(width: 12),
                      Expanded(
                        child: NumberField(
                          controller: minutes,
                          label: context.t('m1.sp.minutes'),
                          enabled: idle,
                          max: 59,
                          check: _duration,
                        ),
                      ),
                    ],
                  ),
                  const SizedBox(height: 12),
                  NumberField(
                    controller: mockExams,
                    label: context.t('m1.package.mockExams'),
                    enabled: idle,
                    max: maxOfferMockExams,
                  ),
                  const SizedBox(height: 12),
                  NumberField(
                    controller: validity,
                    label: context.t('m1.offer.validity'),
                    enabled: idle,
                    min: 1,
                    max: maxOfferValidityDays,
                  ),
                  if (editing)
                    SwitchListTile(
                      contentPadding: EdgeInsets.zero,
                      title: Text(context.t('m1.offer.active')),
                      value: active,
                      onChanged: idle ? (v) => setState(() => active = v) : null,
                    ),
                  AuthSubmit(
                    controller: controller,
                    label: context.t(editing ? 'm1.save' : 'm1.offer.create'),
                    onPressed: submit,
                  ),
                ],
              ),
            ),
          );
        },
      );
}
