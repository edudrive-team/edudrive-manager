import '../../../../core/network/m4_api.dart';
import 'http_m4_repository.dart';
import '../../domain/repositories/communication_repository.dart';

/// Relie les opérations de communication au transport HTTP partagé.
class HttpCommunicationRepository extends HttpM4Repository
    implements CommunicationRepository {
  const HttpCommunicationRepository(M4Api api) : super(api);
}
