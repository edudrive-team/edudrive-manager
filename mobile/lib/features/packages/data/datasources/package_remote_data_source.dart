import '../../../auth/data/datasources/api_transport.dart';
import '../../../auth/data/models/auth_models.dart';
import '../../../auth/data/models/json_read.dart';
import '../../../auth/domain/entities/failure.dart';
import '../../../auth/domain/entities/paged.dart';
import '../../domain/entities/package_entities.dart';
import '../models/package_models.dart';

/// Appels HTTP des forfaits ; [_api] ajoute le jeton (AuthorizedTransport).
class PackageRemoteDataSource {
  PackageRemoteDataSource(this._api);

  final ApiTransport _api;

  static const _admin = '/api/v1/admin';

  Future<StudentPackage?> myPackage() async {
    try {
      return PackageModels.package(await _api.callObject(const ApiRequest.get('/api/v1/me/package')));
    } on DomainFailure catch (e) {
      if (e.code == 'NO_PACKAGE') return null;
      rethrow;
    }
  }

  Future<List<LedgerEntry>> myLedger() async => (await _api.callList(const ApiRequest.get('/api/v1/me/package/ledger')))
      .map((e) => PackageModels.ledger(e as Map<String, dynamic>))
      .toList();

  Future<List<PackageOffer>> offers(bool activeOnly) async =>
      (await _api.callList(ApiRequest.get('$_admin/package-offers', query: {'activeOnly': '$activeOnly'})))
          .map((e) => PackageModels.offer(e as Map<String, dynamic>))
          .toList();

  Future<PackageOffer> createOffer(OfferDraft d) async => PackageModels.offer(
      await _api.callObject(ApiRequest('POST', '$_admin/package-offers', json: PackageModels.offerDraft(d))));

  Future<PackageOffer> updateOffer(String id, OfferDraft d) async => PackageModels.offer(
      await _api.callObject(ApiRequest('PUT', '$_admin/package-offers/$id', json: PackageModels.offerDraft(d))));

  Future<Paged<PackageOverviewItem>> overview(PackageAlert? alert, int page, int size) async => pagedFromJson(
      await _api.callObject(ApiRequest.get('$_admin/packages',
          query: {'page': '$page', 'size': '$size', if (alert != null) 'alert': alert.apiName})),
      PackageModels.overviewItem);

  Future<List<StudentPackage>> studentPackages(String studentId) async =>
      (await _api.callList(ApiRequest.get('$_admin/students/$studentId/packages')))
          .map((e) => PackageModels.package(e as Map<String, dynamic>))
          .toList();

  Future<StudentPackage> assign(String studentId, String offerId, DateTime? startsOn) async =>
      PackageModels.package(await _api.callObject(ApiRequest('POST', '$_admin/students/$studentId/packages',
          json: {'offerId': offerId, if (startsOn != null) 'startsOn': apiDate(startsOn)})));

  Future<StudentPackage> extend(String studentId, String packageId, DateTime newExpiresOn, String reason) async =>
      PackageModels.package(await _api.callObject(ApiRequest(
          'POST', '$_admin/students/$studentId/packages/$packageId/extensions',
          json: {'newExpiresOn': apiDate(newExpiresOn), 'reason': reason})));

  Future<StudentPackage> adjust(
          String studentId, String packageId, int minutes, String reason, String idempotencyKey) async =>
      PackageModels.package(await _api.callObject(ApiRequest(
          'POST', '$_admin/students/$studentId/packages/$packageId/adjustments',
          json: {'minutes': minutes, 'reason': reason}, headers: {'Idempotency-Key': idempotencyKey})));

  Future<List<LedgerEntry>> ledger(String studentId, String packageId) async =>
      (await _api.callList(ApiRequest.get('$_admin/students/$studentId/packages/$packageId/ledger')))
          .map((e) => PackageModels.ledger(e as Map<String, dynamic>))
          .toList();
}
