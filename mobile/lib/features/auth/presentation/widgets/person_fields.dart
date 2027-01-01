import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/entities/failure.dart';
import '../../domain/entities/person_rules.dart';
import 'm1_widgets.dart';

/// Champs et validateurs partagés par tous les formulaires qui décrivent une personne :
/// inscription, connexion, guichet, personnel, profil et contact de l'école.

/// [saved] : valeur déjà enregistrée, acceptée telle quelle même si elle date d'avant ces règles.
String? Function(String?) emailValidator(BuildContext context, {bool required = false, String? saved}) =>
    _contact(context, required, saved, normalizeEmail, 'm1.create.invalidEmail');

String? Function(String?) phoneValidator(BuildContext context, {bool required = false, String? saved}) =>
    _contact(context, required, saved, normalizeMoroccanPhone, 'm1.error.invalidPhone');

/// Prénom ou nom : champ de l'API, libellé et message de refus.
enum PersonName {
  first('firstName', 'm1.create.firstName', 'm1.error.invalidFirstName'),
  last('lastName', 'm1.create.lastName', 'm1.error.invalidLastName');

  const PersonName(this.apiField, this.labelKey, this.errorKey);
  final String apiField, labelKey, errorKey;

  /// Message à afficher sous ce champ si le serveur l'a refusé, sinon null.
  String? refusal(BuildContext context, DomainFailure? failure) =>
      failure?.code == 'INVALID_NAME' && failure!.fields.containsKey(apiField) ? context.t(errorKey) : null;
}

String? Function(String?) nameValidator(BuildContext context, PersonName name) => (value) {
      if ((value ?? '').trim().isEmpty) return context.t('m1.create.required');
      return normalizePersonName(value!) == null ? context.t(name.errorKey) : null;
    };

String? Function(String?) _contact(
  BuildContext context,
  bool required,
  String? saved,
  String? Function(String) normalize,
  String errorKey,
) =>
    (value) {
      final text = (value ?? '').trim();
      if (text.isEmpty) return required ? context.t('m1.create.required') : null;
      return text == saved || normalize(text) != null ? null : context.t(errorKey);
    };

class NameField extends StatelessWidget {
  const NameField({
    super.key,
    required this.name,
    required this.controller,
    required this.enabled,
    this.autofillHint,
    this.errorText,
  });

  final PersonName name;
  final TextEditingController controller;
  final bool enabled;
  final String? autofillHint;

  /// Refus du serveur pour ce champ.
  final String? errorText;

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        maxLength: maxNameLength,
        keyboardType: TextInputType.name,
        textCapitalization: TextCapitalization.words,
        textInputAction: TextInputAction.next,
        autofillHints: [?autofillHint],
        decoration: InputDecoration(label: FittedLabel(context.t(name.labelKey)), errorText: errorText, errorMaxLines: 3),
        validator: nameValidator(context, name),
      );
}

class EmailField extends StatelessWidget {
  const EmailField({
    super.key,
    required this.controller,
    required this.enabled,
    this.required = false,
    this.saved,
    this.autofillHints,
    this.errorText,
  });

  final TextEditingController controller;
  final bool enabled, required;
  final String? saved;
  final List<String>? autofillHints;
  final String? errorText;

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        textDirection: TextDirection.ltr,
        keyboardType: TextInputType.emailAddress,
        textInputAction: TextInputAction.next,
        autocorrect: false,
        enableSuggestions: false,
        autofillHints: autofillHints,
        decoration: InputDecoration(
          label: FittedLabel(context.t('m1.create.email')),
          hint: const FittedLabel('prenom.nom@exemple.com'),
          errorText: errorText,
          errorMaxLines: 3,
        ),
        validator: emailValidator(context, required: required, saved: saved),
      );
}

/// Le serveur normalise (`06…` devient `+2126…`).
class PhoneField extends StatelessWidget {
  const PhoneField({
    super.key,
    required this.controller,
    required this.enabled,
    this.required = false,
    this.saved,
    this.autofillHints,
    this.errorText,
  });

  final TextEditingController controller;
  final bool enabled, required;
  final String? saved;
  final List<String>? autofillHints;
  final String? errorText;

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        textDirection: TextDirection.ltr,
        keyboardType: TextInputType.phone,
        textInputAction: TextInputAction.next,
        autofillHints: autofillHints,
        decoration: InputDecoration(
          label: FittedLabel(context.t('m1.create.phone')),
          hint: const FittedLabel('06 12 34 56 78'),
          errorText: errorText,
          errorMaxLines: 3,
        ),
        validator: phoneValidator(context, required: required, saved: saved),
      );
}

/// Choix « Email » ou « Téléphone », puis le seul champ correspondant. L'API reçoit toujours un
/// unique `identifier` : le contenu de [controller].
class IdentifierField extends StatefulWidget {
  const IdentifierField({super.key, required this.controller, required this.enabled});

  final TextEditingController controller;
  final bool enabled;

  @override
  State<IdentifierField> createState() => _IdentifierFieldState();
}

class _IdentifierFieldState extends State<IdentifierField> {
  /// Un contact déjà rempli (retour depuis un autre écran) choisit son propre champ.
  late bool byPhone = RegExp(r'^\s*[+\d]').hasMatch(widget.controller.text) && !widget.controller.text.contains('@');

  /// Saisie de l'autre champ, retrouvée si l'utilisateur y revient.
  String other = '';

  void _select(bool phone) => setState(() {
        final current = widget.controller.text;
        widget.controller.text = other;
        other = current;
        byPhone = phone;
      });

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Semantics(
            container: true,
            label: context.t('m1.auth.identifier'),
            child: SegmentedButton<bool>(
              key: const Key('identifier-type'),
              segments: [
                ButtonSegment(
                  value: false,
                  label: Text(context.t('m1.create.email')),
                  icon: const Icon(Icons.email_outlined),
                ),
                ButtonSegment(
                  value: true,
                  label: Text(context.t('m1.create.phone')),
                  icon: const Icon(Icons.phone_outlined),
                ),
              ],
              selected: {byPhone},
              onSelectionChanged: widget.enabled ? (v) => _select(v.first) : null,
            ),
          ),
          const SizedBox(height: 12),
          if (byPhone)
            PhoneField(
              key: const Key('identifier-phone'),
              controller: widget.controller,
              enabled: widget.enabled,
              required: true,
              autofillHints: const [AutofillHints.username, AutofillHints.telephoneNumber],
            )
          else
            EmailField(
              key: const Key('identifier-email'),
              controller: widget.controller,
              enabled: widget.enabled,
              required: true,
              autofillHints: const [AutofillHints.username, AutofillHints.email],
            ),
        ],
      );
}
