import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/auth_form.dart';

/// Champs communs au profil et aux fiches du personnel.

String roleLabel(BuildContext context, UserRole role) => context.t('m1.role.${role.name}');

/// Libellé d'une catégorie ; son code seul si l'application ne la connaît pas encore.
String categoryLabel(BuildContext context, String code) =>
    licenseCategories.contains(code) ? context.t('m1.category.$code') : code;

class NameField extends StatelessWidget {
  const NameField({super.key, required this.controller, required this.label, required this.enabled});
  final TextEditingController controller;
  final String label;
  final bool enabled;

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        maxLength: 100,
        textCapitalization: TextCapitalization.words,
        decoration: InputDecoration(labelText: label),
        validator: requiredField(context),
      );
}

class EmailField extends StatelessWidget {
  const EmailField({super.key, required this.controller, required this.enabled});
  final TextEditingController controller;
  final bool enabled;

  static final _format = RegExp(r'^[^@\s]+@[^@\s]+\.[^@\s]+$');

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        textDirection: TextDirection.ltr,
        keyboardType: TextInputType.emailAddress,
        autocorrect: false,
        decoration: InputDecoration(labelText: context.t('m1.create.email')),
        validator: (v) {
          final text = (v ?? '').trim();
          return text.isEmpty || _format.hasMatch(text) ? null : context.t('m1.create.invalidEmail');
        },
      );
}

/// Contrôle rapide ; le serveur normalise (`06…` devient `+2126…`) et reste l'arbitre.
class PhoneField extends StatelessWidget {
  const PhoneField({super.key, required this.controller, required this.enabled});
  final TextEditingController controller;
  final bool enabled;

  static final _format = RegExp(r'^(\+|00)\d{8,15}$|^0[5-7]\d{8}$');

  @override
  Widget build(BuildContext context) => TextFormField(
        controller: controller,
        readOnly: !enabled,
        textDirection: TextDirection.ltr,
        keyboardType: TextInputType.phone,
        decoration: InputDecoration(labelText: context.t('m1.create.phone')),
        validator: (v) {
          final text = (v ?? '').replaceAll(RegExp(r'[\s.()-]'), '');
          return text.isEmpty || _format.hasMatch(text) ? null : context.t('m1.error.invalidPhone');
        },
      );
}

/// Catégories enseignées par un moniteur.
class CategoryChips extends StatelessWidget {
  const CategoryChips({super.key, required this.selected, required this.onChanged});
  final Set<String> selected;
  final ValueChanged<Set<String>>? onChanged;

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(context.t('m1.staff.categories'), style: Theme.of(context).textTheme.titleSmall),
          const SizedBox(height: 8),
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              for (final code in {...licenseCategories, ...selected})
                FilterChip(
                  label: Text(categoryLabel(context, code)),
                  selected: selected.contains(code),
                  onSelected: onChanged == null
                      ? null
                      : (on) => onChanged!(on ? {...selected, code} : ({...selected}..remove(code))),
                ),
            ],
          ),
        ],
      );
}

/// Champ facultatif laissé vide : null, comme l'attend l'API.
String? textOrNull(TextEditingController c) => c.text.trim().isEmpty ? null : c.text.trim();
