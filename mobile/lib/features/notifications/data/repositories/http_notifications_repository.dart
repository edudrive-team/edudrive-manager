import '../../../../core/network/m4_api.dart';
import '../../../communication/data/repositories/http_m4_repository.dart';
import '../../domain/repositories/notifications_repository.dart';

/// Transmet les opérations de notification au transport HTTP partagé.
class HttpNotificationsRepository extends HttpM4Repository
    implements NotificationsRepository {
  const HttpNotificationsRepository(M4Api api) : super(api);
}
