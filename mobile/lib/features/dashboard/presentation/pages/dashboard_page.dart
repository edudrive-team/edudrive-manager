import 'package:material_ui/material_ui.dart';

import '../../../../core/api_client.dart';

class DashboardPage extends StatefulWidget {
  const DashboardPage({super.key, required this.api});
  final EduDriveApi api;
  @override
  State<DashboardPage> createState() => _DashboardPageState();
}

class _DashboardPageState extends State<DashboardPage> {
  late Future<Map<String, dynamic>> data = _load();
  Future<Map<String, dynamic>> _load() async => Map<String, dynamic>.from(
    await widget.api.get('/api/dashboard/fleet') as Map,
  );
  @override
  Widget build(BuildContext context) => RefreshIndicator(
    onRefresh: () async => setState(() => data = _load()),
    child: FutureBuilder<Map<String, dynamic>>(
      future: data,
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
        final values = snapshot.data!;
        final cards = <(String, String)>[
          ('Véhicules', 'total'),
          ('Disponibles', 'available'),
          ('En entretien', 'inMaintenance'),
          ('Hors service', 'outOfService'),
          ('Assurances expirées', 'expiredInsurance'),
          ('Contrôles expirés', 'expiredInspection'),
          ('Entretiens dus', 'maintenanceDue'),
          ('Incidents ouverts', 'vehiclesWithOpenIncident'),
        ];
        return GridView.count(
          crossAxisCount: 2,
          padding: const EdgeInsets.all(12),
          childAspectRatio: 1.55,
          children: cards
              .map(
                (item) => Card(
                  child: Padding(
                    padding: const EdgeInsets.all(12),
                    child: Column(
                      mainAxisAlignment: MainAxisAlignment.center,
                      children: [
                        Text(
                          '${values[item.$2]}',
                          style: Theme.of(context).textTheme.headlineMedium,
                        ),
                        Text(item.$1, textAlign: TextAlign.center),
                      ],
                    ),
                  ),
                ),
              )
              .toList(),
        );
      },
    ),
  );
}
