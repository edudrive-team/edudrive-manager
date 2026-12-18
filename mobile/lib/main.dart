import 'package:flutter/material.dart';
import 'core/api_client.dart';
import 'features/communication/presentation/pages/communication_page.dart';
import 'features/dashboard/presentation/pages/dashboard_page.dart';
import 'features/fleet/presentation/pages/fleet_page.dart';
import 'features/notifications/presentation/pages/notifications_page.dart';

/// Starts the Flutter application and builds the shared app shell.

void main() {
  const baseUrl = String.fromEnvironment(
    'EDUDRIVE_API_URL',
    defaultValue: 'http://localhost:8080',
  );
  runApp(EduDriveApp(api: EduDriveApi(baseUrl: baseUrl)));
}

/// Flutter EduDriveApp screen or component. It owns this part of the interface and uses the shared API client for server communication.
class EduDriveApp extends StatelessWidget {
  const EduDriveApp({super.key, required this.api});
  final EduDriveApi api;

  @override
  Widget build(BuildContext context) => MaterialApp(
        title: 'EduDrive Manager',
        theme: ThemeData(colorSchemeSeed: const Color(0xff146b62), useMaterial3: true),
        home: HomePage(api: api),
      );
}

class HomePage extends StatefulWidget {
  const HomePage({super.key, required this.api});
  final EduDriveApi api;
  @override
  State<HomePage> createState() => _HomePageState();
}

class _HomePageState extends State<HomePage> {
  int index = 0;
  @override
  Widget build(BuildContext context) {
    final pages = <Widget>[
      DashboardPage(api: widget.api),
      FleetPage(api: widget.api),
      NotificationsPage(api: widget.api),
      CommunicationPage(api: widget.api),
    ];
    return Scaffold(
      appBar: AppBar(title: const Text('EduDrive Manager')),
      body: SafeArea(child: pages[index]),
      bottomNavigationBar: NavigationBar(
        selectedIndex: index,
        onDestinationSelected: (value) => setState(() => index = value),
        destinations: const [
          NavigationDestination(icon: Icon(Icons.space_dashboard_outlined), label: 'Tableau de bord'),
          NavigationDestination(icon: Icon(Icons.directions_car_outlined), label: 'Flotte'),
          NavigationDestination(icon: Icon(Icons.notifications_outlined), label: 'Notifications'),
          NavigationDestination(icon: Icon(Icons.forum_outlined), label: 'Communication'),
        ],
      ),
    );
  }
}
