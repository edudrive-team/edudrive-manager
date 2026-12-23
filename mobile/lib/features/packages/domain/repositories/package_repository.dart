import '../../../auth/domain/entities/paged.dart';
import '../entities/package_entities.dart';

/// Forfaits : espace élève (`/me/package`) et secrétariat (`/admin/...`).
abstract interface class PackageRepository {
  /// Forfait courant de l'élève connecté, ou null s'il n'en a pas.
  Future<StudentPackage?> myPackage();

  Future<List<LedgerEntry>> myLedger();

  Future<List<PackageOffer>> offers({bool activeOnly = false});

  Future<PackageOffer> createOffer(OfferDraft draft);

  Future<PackageOffer> updateOffer(String offerId, OfferDraft draft);

  Future<Paged<PackageOverviewItem>> overview({PackageAlert? alert, int page = 0, int size = 20});

  /// Historique des forfaits d'un élève, le plus récent d'abord.
  Future<List<StudentPackage>> studentPackages(String studentId);

  Future<StudentPackage> assign({required String studentId, required String offerId, DateTime? startsOn});

  Future<StudentPackage> extend({
    required String studentId,
    required String packageId,
    required DateTime newExpiresOn,
    required String reason,
  });

  /// [idempotencyKey] : même clé pour un même ajustement, y compris en cas de nouvel essai.
  Future<StudentPackage> adjust({
    required String studentId,
    required String packageId,
    required int minutes,
    required String reason,
    required String idempotencyKey,
  });

  Future<List<LedgerEntry>> ledger({required String studentId, required String packageId});
}
