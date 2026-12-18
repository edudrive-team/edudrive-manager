import 'dart:convert';

import 'package:material_ui/material_ui.dart';
import 'package:image_picker/image_picker.dart';

import '../../../../core/api_client.dart';

class FleetPage extends StatefulWidget {
  const FleetPage({super.key, required this.api});
  final EduDriveApi api;
  @override
  State<FleetPage> createState() => _FleetPageState();
}

class _FleetPageState extends State<FleetPage> {
  late Future<List<dynamic>> vehicles = _load();
  Future<List<dynamic>> _load() async =>
      (await widget.api.get('/api/fleet/vehicles') as List<dynamic>);
  void _refresh() => setState(() => vehicles = _load());

  Future<void> _registerVehicle() async {
    final registration = TextEditingController();
    final make = TextEditingController();
    final model = TextEditingController();
    final year = TextEditingController(text: '${DateTime.now().year}');
    final values = await showDialog<List<String>>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('Ajouter un véhicule'),
        content: SingleChildScrollView(
          child: Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              TextField(
                controller: registration,
                decoration: const InputDecoration(labelText: 'Immatriculation'),
              ),
              TextField(
                controller: make,
                decoration: const InputDecoration(labelText: 'Marque'),
              ),
              TextField(
                controller: model,
                decoration: const InputDecoration(labelText: 'Modèle'),
              ),
              TextField(
                controller: year,
                keyboardType: TextInputType.number,
                decoration: const InputDecoration(labelText: 'Année'),
              ),
            ],
          ),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Annuler'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, [
              registration.text,
              make.text,
              model.text,
              year.text,
            ]),
            child: const Text('Enregistrer'),
          ),
        ],
      ),
    );
    if (values == null || values.any((v) => v.trim().isEmpty) || !mounted) {
      return;
    }
    final expiry = DateTime(
      DateTime.now().year + 1,
      DateTime.now().month,
      DateTime.now().day,
    ).toIso8601String().substring(0, 10);
    try {
      await widget.api.post('/api/fleet/vehicles', {
        'registration': values[0],
        'make': values[1],
        'model': values[2],
        'year': int.parse(values[3]),
        'fuelType': 'GASOLINE',
        'tankCapacityLiters': 60,
        'odometerKm': 0,
        'maintenanceIntervalKm': 10000,
        'insuranceValidFrom': DateTime.now().toIso8601String().substring(0, 10),
        'insuranceValidUntil': expiry,
        'inspectionValidUntil': expiry,
      });
      _refresh();
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Véhicule non enregistré : $error')),
        );
      }
    }
  }

  Future<void> _recordReading(Map<String, dynamic> vehicle) async {
    final odometer = TextEditingController(text: '${vehicle['odometerKm']}');
    final fuel = TextEditingController(text: '0');
    final values = await showDialog<List<String>>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('Relevé · ${vehicle['registration']}'),
        content: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            TextField(
              controller: odometer,
              keyboardType: TextInputType.number,
              decoration: const InputDecoration(labelText: 'Kilométrage (km)'),
            ),
            TextField(
              controller: fuel,
              keyboardType: const TextInputType.numberWithOptions(
                decimal: true,
              ),
              decoration: const InputDecoration(
                labelText: 'Carburant ajouté (L)',
              ),
            ),
          ],
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Annuler'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, [odometer.text, fuel.text]),
            child: const Text('Enregistrer'),
          ),
        ],
      ),
    );
    if (values == null || !mounted) return;
    try {
      await widget.api.post('/api/fleet/vehicles/${vehicle['id']}/readings', {
        'recordedAt': DateTime.now().toUtc().toIso8601String(),
        'odometerKm': int.parse(values[0]),
        'fuelLiters': double.parse(values[1]),
        'source': 'MANUAL',
      });
      _refresh();
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          SnackBar(content: Text('Relevé non enregistré : $error')),
        );
      }
    }
  }

  Future<void> _report(Map<String, dynamic> vehicle) async {
    final controller = TextEditingController();
    final description = await showDialog<String>(
      context: context,
      builder: (context) => AlertDialog(
        title: Text('Signaler ${vehicle['registration']}'),
        content: TextField(
          controller: controller,
          maxLines: 3,
          decoration: const InputDecoration(labelText: 'Décrire le problème'),
        ),
        actions: [
          TextButton(
            onPressed: () => Navigator.pop(context),
            child: const Text('Annuler'),
          ),
          FilledButton(
            onPressed: () => Navigator.pop(context, controller.text.trim()),
            child: const Text('Signaler'),
          ),
        ],
      ),
    );
    if (description == null || description.isEmpty || !mounted) return;
    final key = base64Url.encode(
      utf8.encode('${vehicle['id']}:${DateTime.now().microsecondsSinceEpoch}'),
    );
    try {
      final created = await widget.api.post(
        '/api/fleet/vehicles/${vehicle['id']}/incidents',
        {'description': description},
        headers: {'Idempotency-Key': key},
      );
      if (!mounted) return;
      final addPhoto = await showDialog<bool>(
        context: context,
        builder: (context) => AlertDialog(
          title: const Text('Ajouter une photo ?'),
          content: const Text('La photo sera jointe à cet incident.'),
          actions: [
            TextButton(
              onPressed: () => Navigator.pop(context, false),
              child: const Text('Plus tard'),
            ),
            FilledButton(
              onPressed: () => Navigator.pop(context, true),
              child: const Text('Choisir une photo'),
            ),
          ],
        ),
      );
      if (addPhoto == true) {
        try {
          final photo = await ImagePicker().pickImage(
            source: ImageSource.gallery,
            imageQuality: 85,
          );
          if (photo != null) {
            await widget.api.uploadIncidentPhoto(
              '${vehicle['id']}',
              '${(created as Map)['id']}',
              photo,
            );
          }
        } catch (error) {
          if (mounted) {
            ScaffoldMessenger.of(context).showSnackBar(
              SnackBar(
                content: Text(
                  'Incident enregistré, photo non ajoutée : $error',
                ),
              ),
            );
          }
        }
      }
      if (mounted) {
        ScaffoldMessenger.of(context).showSnackBar(
          const SnackBar(
            content: Text('Incident enregistré. Véhicule bloqué.'),
          ),
        );
      }
      _refresh();
    } catch (error) {
      if (mounted) {
        ScaffoldMessenger.of(context)
            .showSnackBar(SnackBar(content: Text('Échec : $error')));
      }
    }
  }

  @override
  Widget build(BuildContext context) => RefreshIndicator(
    onRefresh: () async => _refresh(),
    child: FutureBuilder<List<dynamic>>(
      future: vehicles,
      builder: (context, snapshot) {
        if (snapshot.connectionState == ConnectionState.waiting) {
          return const Center(child: CircularProgressIndicator());
        }
        if (snapshot.hasError) {
          return ListView(
            children: [
              Padding(
                padding: const EdgeInsets.all(24),
                child: Text('API indisponible : ${snapshot.error}'),
              ),
            ],
          );
        }
        final items = snapshot.data ?? [];
        return ListView.builder(
          padding: const EdgeInsets.all(12),
          itemCount: items.length + 1,
          itemBuilder: (context, index) {
            if (index == 0) {
              return Padding(
                padding: const EdgeInsets.only(bottom: 8),
                child: FilledButton.icon(
                  onPressed: _registerVehicle,
                  icon: const Icon(Icons.add),
                  label: const Text('Ajouter un véhicule'),
                ),
              );
            }
            final vehicle = Map<String, dynamic>.from(items[index - 1] as Map);
            final status = '${vehicle['status']}';
            return Card(
              child: ListTile(
                leading: Icon(
                  status == 'AVAILABLE'
                      ? Icons.directions_car
                      : Icons.car_repair,
                ),
                title: Text(
                  '${vehicle['registration']} · ${vehicle['make']} ${vehicle['model']}',
                ),
                subtitle: Text(
                  '$status · ${vehicle['odometerKm']} km · prochain entretien ${vehicle['nextMaintenanceAtKm']} km',
                ),
                trailing: IconButton(
                  tooltip: 'Déclarer un incident',
                  icon: const Icon(Icons.report_problem_outlined),
                  onPressed: () => _report(vehicle),
                ),
                onTap: () => _recordReading(vehicle),
              ),
            );
          },
        );
      },
    ),
  );
}
