import 'package:material_ui/material_ui.dart';

import '../../../../core/config/m2_dependencies.dart';
import '../../../../core/localization/app_strings.dart';
import '../../../../core/widgets/async_panel.dart';
import '../../../../core/widgets/command_dialog.dart';
import '../../domain/entities/booking_models.dart';

class LessonTypesPage extends StatefulWidget {
  const LessonTypesPage({super.key});
  @override
  State<LessonTypesPage> createState() => _LessonTypesPageState();
}

class _LessonTypesPageState extends State<LessonTypesPage> {
  int revision = 0;
  Future<void> edit([LessonType? type]) async {
    final d = M2Scope.of(context),
        name = TextEditingController(text: type?.name),
        category = TextEditingController(text: type?.category);
    int duration = type?.durationMinutes ?? 60;
    try {
      await showCommand<LessonType>(
        context,
        canRetry: type != null,
        title: context.t(type == null ? 'createType' : 'edit'),
        fields: (ctx, locked) => StatefulBuilder(
          builder: (ctx, update) => Column(
            children: [
              TextFormField(
                controller: name,
                readOnly: locked,
                decoration: InputDecoration(labelText: ctx.t('name')),
                validator: (v) => requiredText(ctx, v),
                maxLength: 120,
              ),
              TextFormField(
                controller: category,
                readOnly: locked,
                decoration: InputDecoration(labelText: ctx.t('category')),
                validator: (v) => requiredText(ctx, v),
                maxLength: 30,
              ),
              DropdownButtonFormField<int>(
                initialValue: duration,
                decoration: InputDecoration(labelText: ctx.t('duration')),
                items: [30, 60, 90]
                    .map(
                      (m) => DropdownMenuItem(
                        value: m,
                        child: Text(ctx.t('minutes', {'value': '$m'})),
                      ),
                    )
                    .toList(),
                onChanged: locked ? null : (v) => update(() => duration = v!),
              ),
            ],
          ),
        ),
        prepare: () {
          final title = name.text.trim(),
              license = category.text.trim(),
              minutes = duration;
          return () => d.booking.saveType(
            id: type?.id,
            name: title,
            category: license,
            duration: minutes,
          );
        },
      );
    } finally {
      name.dispose();
      category.dispose();
    }
    if (mounted) setState(() => revision++);
  }

  @override
  Widget build(BuildContext context) {
    final d = M2Scope.of(context);
    return ListView(
      padding: const EdgeInsets.all(20),
      children: [
        Text(
          context.t('types'),
          style: Theme.of(context).textTheme.headlineSmall,
        ),
        if (d.session.can('MANAGE_TYPES'))
          FilledButton.icon(
            onPressed: edit,
            icon: const Icon(Icons.add),
            label: Text(context.t('createType')),
          ),
        AsyncPanel<List<LessonType>>(
          revision: revision,
          load: d.booking.types,
          builder: (types) => Column(
            children: [
              if (types.isEmpty) Text(context.t('empty')),
              for (final type in types)
                Card(
                  child: ListTile(
                    title: Text(type.name),
                    subtitle: Text(
                      '${type.category} · ${context.t('minutes', {'value': '${type.durationMinutes}'})}',
                    ),
                    trailing: d.session.can('MANAGE_TYPES')
                        ? IconButton(
                            tooltip: context.t('edit'),
                            onPressed: () => edit(type),
                            icon: const Icon(Icons.edit_outlined),
                          )
                        : null,
                  ),
                ),
            ],
          ),
        ),
      ],
    );
  }
}
