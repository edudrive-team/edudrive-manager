import 'package:image_picker/image_picker.dart';

import '../../../../core/api_client.dart';
import '../../../communication/data/repositories/http_m4_repository.dart';
import '../../domain/repositories/fleet_repository.dart';

/// Relie les opérations de flotte au transport HTTP partagé.
class HttpFleetRepository extends HttpM4Repository implements FleetRepository {
  const HttpFleetRepository(super.api);
  @override
  Future<void> uploadIncidentPhoto(
    String vehicleId,
    String incidentId,
    String path,
  ) async {
    final transport = api.transport;
    if (transport is! EduDriveApi) {
      throw StateError('Photo indisponible pour ce transport.');
    }
    await transport.uploadIncidentPhoto(vehicleId, incidentId, XFile(path));
  }
}
