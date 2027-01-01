import 'package:material_ui/material_ui.dart';

import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/domain/entities/user_role.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Champs communs au profil et aux fiches du personnel.

String roleLabel(BuildContext context, UserRole role) => context.t('m1.role.${role.name}');

/// Catégories enseignées par un moniteur.
class CategoryChips extends StatelessWidget {
  const CategoryChips({super.key, required this.load, required this.selected, required this.onChanged});

  /// Catégories proposées par l'école ; celles déjà cochées restent visibles.
  final Future<List<LicenseCategory>> Function() load;
  final Set<String> selected;
  final ValueChanged<Set<String>>? onChanged;

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(context.t('m1.staff.categories'), style: Theme.of(context).textTheme.titleSmall),
          const SizedBox(height: 8),
          M1AsyncView<List<LicenseCategory>>(
            load: load,
            builder: (context, offered, _) => Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final c in [
                  ...offered,
                  for (final code in selected)
                    if (!offered.any((o) => o.code == code)) LicenseCategory(code: code, label: ''),
                ])
                  FilterChip(
                    label: Text(categoryLabel(context, c)),
                    selected: selected.contains(c.code),
                    onSelected: onChanged == null
                        ? null
                        : (on) => onChanged!(on ? {...selected, c.code} : ({...selected}..remove(c.code))),
                  ),
              ],
            ),
          ),
        ],
      );
}

/// Sous l'email et le téléphone : un nouveau contact n'est pris en compte qu'une fois confirmé.
class ContactChangeHint extends StatelessWidget {
  const ContactChangeHint({super.key});

  @override
  Widget build(BuildContext context) => Padding(
        padding: const EdgeInsets.only(top: 8),
        child: Text(context.t('m1.contact.editHint'), style: Theme.of(context).textTheme.bodySmall),
      );
}

/// Champ facultatif laissé vide : null, comme l'attend l'API.
String? textOrNull(TextEditingController c) => c.text.trim().isEmpty ? null : c.text.trim();
