import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../domain/entities/license_categories.dart';
import 'auth_form.dart';
import 'm1_widgets.dart';

/// Codes dont le libellé est traduit (`m1.category.<code>`). Ce n'est pas la liste proposée, qui
/// vient du serveur : une autre catégorie s'affiche avec le libellé du serveur.
const translatedCategories = {'A', 'B', 'C', 'D'};

String categoryLabel(BuildContext context, LicenseCategory category) => translatedCategories.contains(category.code)
    ? context.t('m1.category.${category.code}')
    : '${category.code} – ${category.label}';

/// Liste des catégories proposées par l'école, avec attente et nouvel essai.
///
/// Tant que la liste n'est pas chargée, aucun champ n'est validé : l'écran vérifie aussi qu'une
/// catégorie est choisie avant l'envoi.
class LicenseCategoryField extends StatelessWidget {
  const LicenseCategoryField({
    super.key,
    this.fieldKey,
    required this.load,
    required this.value,
    required this.decoration,
    required this.onChanged,
  });

  final Key? fieldKey;
  final Future<List<LicenseCategory>> Function() load;

  /// Catégorie actuelle : gardée dans la liste même si l'école ne la propose plus.
  final String? value;
  final InputDecoration decoration;
  final ValueChanged<String?>? onChanged;

  @override
  Widget build(BuildContext context) => M1AsyncView<List<LicenseCategory>>(
        load: load,
        builder: (context, offered, _) => DropdownButtonFormField<String>(
          key: fieldKey,
          initialValue: value,
          isExpanded: true,
          decoration: decoration,
          validator: requiredField(context),
          items: [
            for (final c in offered) DropdownMenuItem(value: c.code, child: FittedLabel(categoryLabel(context, c))),
            if (value != null && !offered.any((c) => c.code == value))
              DropdownMenuItem(
                value: value,
                child: FittedLabel(categoryLabel(context, LicenseCategory(code: value!, label: ''))),
              ),
          ],
          onChanged: onChanged,
        ),
      );
}
