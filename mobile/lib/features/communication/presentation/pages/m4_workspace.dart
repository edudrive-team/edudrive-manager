import 'package:material_ui/material_ui.dart';

import '../../../../core/network/api_transport.dart';
import '../../../../core/network/m4_api.dart';
import '../../../fleet/data/repositories/http_fleet_repository.dart';
import '../../../fleet/presentation/pages/fleet_page.dart';
import '../../../dashboard/data/repositories/http_dashboard_repository.dart';
import '../../../dashboard/presentation/pages/dashboard_page.dart';
import '../../../notifications/data/repositories/http_notifications_repository.dart';
import '../../../notifications/presentation/pages/notifications_page.dart';
import '../../data/repositories/http_communication_repository.dart';
import '../widgets/m4_widgets.dart';
import 'communication_page.dart';

/// Assemble les quatre écrans de gestion avec le transport de la session courante.
class M4ManagementPage extends StatelessWidget {
  const M4ManagementPage({
    super.key,
    required this.transport,
    required this.actor,
  });
  final ApiTransport transport;
  final String actor;
  @override
  Widget build(BuildContext context) {
    final api = M4Api(transport);
    return M4Workspace(
      labels: const ['dashboard', 'fleet', 'notifications', 'communication'],
      pages: [
        DashboardPage(api: HttpDashboardRepository(api)),
        FleetPage(api: HttpFleetRepository(api)),
        NotificationsPage(api: HttpNotificationsRepository(api), actor: actor),
        CommunicationPage(api: HttpCommunicationRepository(api), actor: actor),
      ],
    );
  }
}
