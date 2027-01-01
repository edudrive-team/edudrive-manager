import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m1_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../auth/domain/entities/license_categories.dart';
import '../../../auth/presentation/widgets/license_category_field.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';

/// Administrateur : catégories proposées par l'école. Chaque changement est enregistré aussitôt,
/// indépendamment du reste de la configuration.
class LicenseCategorySwitches extends StatelessWidget {
  const LicenseCategorySwitches({super.key});

  @override
  Widget build(BuildContext context) => M1AsyncView<List<ManagedCategory>>(
        load: M1Scope.of(context).manageSettings.categories,
        builder: (context, categories, _) => _Switches(initial: categories),
      );
}

class _Switches extends StatefulWidget {
  const _Switches({required this.initial});
  final List<ManagedCategory> initial;

  @override
  State<_Switches> createState() => _SwitchesState();
}

class _SwitchesState extends State<_Switches> {
  late List<ManagedCategory> categories = widget.initial;
  bool busy = false;

  Future<void> _set(ManagedCategory category, bool active) async {
    final settings = M1Scope.of(context).manageSettings;
    final messenger = ScaffoldMessenger.of(context)..clearSnackBars();
    setState(() => busy = true);
    try {
      final updated = await settings.setCategoryActive(category.code, active);
      if (mounted) setState(() => categories = updated);
    } catch (e) {
      if (mounted) messenger.showSnackBar(SnackBar(content: Text(failureMessage(context, e))));
    } finally {
      if (mounted) setState(() => busy = false);
    }
  }

  @override
  Widget build(BuildContext context) => Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Text(context.t('m1.settings.categoriesHint')),
          for (final c in categories)
            SwitchListTile(
              key: ValueKey('category-${c.code}'),
              contentPadding: EdgeInsets.zero,
              title: Text(categoryLabel(context, c)),
              value: c.active,
              onChanged: busy ? null : (on) => _set(c, on),
            ),
        ],
      );
}
