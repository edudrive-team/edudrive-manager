import '../../../../core/network/m4_api.dart';
import '../../../communication/data/repositories/http_m4_repository.dart';
import '../../domain/repositories/dashboard_repository.dart';

/// Relie la supervision au transport HTTP partagé.
class HttpDashboardRepository extends HttpM4Repository
    implements DashboardRepository {
  const HttpDashboardRepository(M4Api api) : super(api);
}
