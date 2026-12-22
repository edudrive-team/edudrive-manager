import '../../../communication/domain/repositories/m4_repository.dart';

/// Contrat utilisé par les écrans de flotte pour charger et modifier les données.
abstract interface class FleetRepository implements M4Repository {
  Future<void> uploadIncidentPhoto(
    String vehicleId,
    String incidentId,
    String path,
  );
}
