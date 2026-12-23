import '../../../auth/domain/entities/paged.dart';
import '../../domain/entities/package_entities.dart';
import '../../domain/repositories/package_repository.dart';
import '../datasources/package_remote_data_source.dart';

class PackageRepositoryImpl implements PackageRepository {
  PackageRepositoryImpl(this._remote);

  final PackageRemoteDataSource _remote;

  @override
  Future<StudentPackage?> myPackage() => _remote.myPackage();

  @override
  Future<List<LedgerEntry>> myLedger() => _remote.myLedger();

  @override
  Future<List<PackageOffer>> offers({bool activeOnly = false}) => _remote.offers(activeOnly);

  @override
  Future<PackageOffer> createOffer(OfferDraft draft) => _remote.createOffer(draft);

  @override
  Future<PackageOffer> updateOffer(String offerId, OfferDraft draft) => _remote.updateOffer(offerId, draft);

  @override
  Future<Paged<PackageOverviewItem>> overview({PackageAlert? alert, int page = 0, int size = 20}) =>
      _remote.overview(alert, page, size);

  @override
  Future<List<StudentPackage>> studentPackages(String studentId) => _remote.studentPackages(studentId);

  @override
  Future<StudentPackage> assign({required String studentId, required String offerId, DateTime? startsOn}) =>
      _remote.assign(studentId, offerId, startsOn);

  @override
  Future<StudentPackage> extend({
    required String studentId,
    required String packageId,
    required DateTime newExpiresOn,
    required String reason,
  }) =>
      _remote.extend(studentId, packageId, newExpiresOn, reason);

  @override
  Future<StudentPackage> adjust({
    required String studentId,
    required String packageId,
    required int minutes,
    required String reason,
    required String idempotencyKey,
  }) =>
      _remote.adjust(studentId, packageId, minutes, reason, idempotencyKey);

  @override
  Future<List<LedgerEntry>> ledger({required String studentId, required String packageId}) =>
      _remote.ledger(studentId, packageId);
}
