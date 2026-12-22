import 'package:material_ui/material_ui.dart';
import 'package:image_picker/image_picker.dart';

import '../../domain/repositories/fleet_repository.dart';
import '../../../communication/presentation/widgets/m4_widgets.dart';

/// Affiche la flotte et les actions disponibles pour chaque véhicule.
class FleetPage extends StatefulWidget {
  const FleetPage({super.key, required this.api});
  final FleetRepository api;
  @override
  State<FleetPage> createState() => _FleetPageState();
}

/// Recharge les véhicules après une action et présente les formulaires et historiques.
class _FleetPageState extends State<FleetPage> {
  int revision = 0;
  /// Ouvre le formulaire de création puis recharge la flotte.
  Future<void> create() async {
    final ok = await m4Form(context, 'add', const [
      M4Field('registration'),
      M4Field('make'),
      M4Field('model'),
      M4Field('year', number: true),
      M4Field('licenseCategory', initial: 'B'),
      M4Field('gearbox', options: ['MANUAL', 'AUTOMATIC']),
      M4Field(
        'fuelType',
        options: ['GASOLINE', 'DIESEL', 'ELECTRIC', 'HYBRID'],
      ),
      M4Field('tankCapacityLiters', number: true),
      M4Field('odometerKm', number: true),
      M4Field('maintenanceIntervalKm', number: true, initial: '10000'),
      M4Field('insuranceValidFrom'),
      M4Field('insuranceValidUntil'),
      M4Field('inspectionValidUntil'),
    ], (v, _) => widget.api.post('/api/fleet/vehicles', v));
    if (ok && mounted) setState(() => revision++);
  }

  /// Prépare les champs de l'opération choisie et envoie la demande correspondante.
  Future<void> action(String id, String action) async {
    // Chaque opération demande ses propres champs.
    final fields = switch (action) {
      'reading' => const [
        M4Field('odometerKm', number: true),
        M4Field('fuelLiters', number: true),
      ],
      'incident' => const [
        M4Field('description'),
        M4Field('severity', options: ['LOW', 'MEDIUM', 'HIGH']),
      ],
      'insurance' => const [
        M4Field('insurer'),
        M4Field('policyNumber'),
        M4Field('validFrom'),
        M4Field('validUntil'),
      ],
      'inspection' => const [
        M4Field('inspectedAt'),
        M4Field('validUntil'),
        M4Field('result', options: ['PASSED', 'FAILED', 'CONDITIONAL']),
      ],
      'repair' => const [
        M4Field('description'),
        M4Field('incidentId', optional: true),
      ],
      _ => const [
        M4Field('description'),
        M4Field('dueDate', optional: true),
        M4Field('dueOdometerKm', number: true, optional: true),
      ],
    };
    final path = const {
      'reading': 'readings',
      'incident': 'incidents',
      'insurance': 'insurance',
      'inspection': 'inspections',
      'repair': 'repairs',
      'maintenance': 'maintenance',
    }[action]!;
    String? incidentId;
    final ok = await m4Form(context, action, fields, (v, key) async {
      if (action == 'reading') {
        v['recordedAt'] = DateTime.now().toUtc().toIso8601String();
        v['source'] = 'MANUAL';
      }
      final result = await widget.api.post(
        '/api/fleet/vehicles/$id/$path',
        v,
        key: action == 'incident' ? key : null,
      );
      if (action == 'incident' && result is Map)
        incidentId = result['id']?.toString();
      return result;
    });
    if (ok && mounted) {
      setState(() => revision++);
      // La photo est proposée après l'enregistrement de l'incident.
      if (action == 'incident' && incidentId != null) {
        final add = await showDialog<bool>(
          context: context,
          builder: (ctx) => AlertDialog(
            title: Text(m4t(ctx, 'photo')),
            actions: [
              TextButton(
                onPressed: () => Navigator.pop(ctx, false),
                child: Text(m4t(ctx, 'cancel')),
              ),
              FilledButton(
                onPressed: () => Navigator.pop(ctx, true),
                child: Text(m4t(ctx, 'photo')),
              ),
            ],
          ),
        );
        if (add == true && mounted) {
          try {
            final image = await ImagePicker().pickImage(
              source: ImageSource.gallery,
              imageQuality: 85,
            );
            if (image != null)
              await widget.api.uploadIncidentPhoto(id, incidentId!, image.path);
          } catch (e) {
            if (mounted)
              ScaffoldMessenger.of(context)
                  .showSnackBar(SnackBar(content: Text(e.toString())));
          }
        }
      }
    }
  }

  /// Affiche les enregistrements du véhicule et les actions de clôture disponibles.
  Future<void> history(String id, String path) async {
    try {
      final data = await widget.api.get(
        '/api/fleet/vehicles/' + id + '/' + path,
      );
      if (!mounted) return;
      await showDialog<void>(
        context: context,
        builder: (ctx) => AlertDialog(
          title: Text(m4t(ctx, 'history')),
          content: SizedBox(
            width: 450,
            child: ListView(
              shrinkWrap: true,
              children: [
                if (data is List)
                  for (final item in data)
                    ListTile(
                      title: Text(item.toString()),
                      trailing:
                          ((path == 'maintenance' &&
                                  item['completedAt'] == null) ||
                              (path == 'repairs' && item['closedAt'] == null))
                          ? IconButton(
                              icon: const Icon(Icons.check),
                              tooltip: m4t(ctx, 'complete'),
                              onPressed: () async {
                                try {
                                  await widget.api.post(
                                    '/api/fleet/vehicles/$id/$path/' +
                                        item['id'].toString() +
                                        '/complete',
                                    {},
                                  );
                                  if (ctx.mounted) Navigator.pop(ctx);
                                  if (mounted) setState(() => revision++);
                                } catch (e) {
                                  if (ctx.mounted)
                                    ScaffoldMessenger.of(ctx).showSnackBar(
                                      SnackBar(content: Text(e.toString())),
                                    );
                                }
                              },
                            )
                          : path == 'incidents' && item['resolvedAt'] == null
                          ? IconButton(
                              tooltip: m4t(ctx, 'resolve'),
                              icon: const Icon(Icons.check),
                              onPressed: () async {
                                try {
                                  await widget.api.post(
                                    '/api/fleet/vehicles/' +
                                        id +
                                        '/incidents/' +
                                        item['id'].toString() +
                                        '/resolve',
                                    {},
                                  );
                                  if (ctx.mounted) Navigator.pop(ctx);
                                  if (mounted) setState(() => revision++);
                                } catch (e) {
                                  if (ctx.mounted)
                                    ScaffoldMessenger.of(ctx).showSnackBar(
                                      SnackBar(content: Text(e.toString())),
                                    );
                                }
                              },
                            )
                          : null,
                    ),
              ],
            ),
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(ctx),
              child: Text(m4t(ctx, 'cancel')),
            ),
          ],
        ),
      );
    } catch (e) {
      if (mounted)
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text(e.toString())));
    }
  }

  @override
  Widget build(BuildContext context) => Column(
    children: [
      Align(
        alignment: AlignmentDirectional.centerEnd,
        child: Wrap(
          children: [
            IconButton(
              tooltip: m4t(context, 'refresh'),
              onPressed: () => setState(() => revision++),
              icon: const Icon(Icons.refresh),
            ),
            FilledButton.icon(
              onPressed: create,
              icon: const Icon(Icons.add),
              label: Text(m4t(context, 'add')),
            ),
          ],
        ),
      ),
      Expanded(
        child: M4List(
          load: () => widget.api.get('/api/fleet/vehicles'),
          revision: revision,
          row: (v) => Card(
            child: ListTile(
              leading: const Icon(Icons.directions_car_outlined),
              title: Text(
                v['registration'].toString() +
                    ' · ' +
                    v['make'].toString() +
                    ' ' +
                    v['model'].toString(),
              ),
              subtitle: Text(
                v['status'].toString() +
                    ' · ' +
                    v['odometerKm'].toString() +
                    ' km',
              ),
              trailing: PopupMenuButton<String>(
                onSelected: (a) {
                  final id = v['id'].toString();
                  if (a == 'incidents') {
                    history(id, 'incidents');
                  } else if ([
                    'maintenanceHistory',
                    'insuranceHistory',
                    'inspectionHistory',
                    'repairHistory',
                  ].contains(a)) {
                    final path = const {
                      'maintenanceHistory': 'maintenance',
                      'insuranceHistory': 'insurance',
                      'inspectionHistory': 'inspections',
                      'repairHistory': 'repairs',
                    }[a]!;
                    history(id, path);
                  } else if (a == 'history') {
                    history(id, 'readings');
                  } else {
                    action(id, a);
                  }
                },
                itemBuilder: (_) => [
                  for (final a in [
                    'reading',
                    'incident',
                    'maintenance',
                    'incidents',
                    'history',
                    'insurance',
                    'inspection',
                    'repair',
                    'maintenanceHistory',
                    'insuranceHistory',
                    'inspectionHistory',
                    'repairHistory',
                  ])
                    PopupMenuItem(value: a, child: Text(m4t(context, a))),
                ],
              ),
            ),
          ),
        ),
      ),
    ],
  );
}
