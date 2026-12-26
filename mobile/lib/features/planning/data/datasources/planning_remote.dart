import '../../../booking/data/datasources/booking_remote.dart';

/// Adaptateur partagé de lecture JSON, distinct des modèles du domaine.
class PlanningRemote extends BookingRemote {
  PlanningRemote(super.api);
}
