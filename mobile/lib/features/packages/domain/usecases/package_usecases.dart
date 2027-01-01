import 'dart:math';

import '../../../auth/domain/entities/failure.dart';
import '../../../auth/domain/entities/paged.dart';
import '../entities/package_entities.dart';
import '../repositories/package_repository.dart';

/// Limites du serveur pour une offre ou un ajustement, et pour un motif.
const maxMinutes = 60000;
const maxReasonLength = 255;
const minOfferMinutes = 30;
const maxOfferNameLength = 150;
const maxOfferMockExams = 100;
const maxOfferValidityDays = 1095;

class GetMyPackage {
  const GetMyPackage(this._repository);
  final PackageRepository _repository;

  Future<StudentPackage?> call() => _repository.myPackage();
}

class GetMyLedger {
  const GetMyLedger(this._repository);
  final PackageRepository _repository;

  Future<List<LedgerEntry>> call() => _repository.myLedger();
}

class GetOffers {
  const GetOffers(this._repository);
  final PackageRepository _repository;

  Future<List<PackageOffer>> call({bool activeOnly = false}) => _repository.offers(activeOnly: activeOnly);

  /// L'API n'a pas de lecture unitaire : l'offre est cherchée dans le catalogue complet.
  Future<PackageOffer> byId(String id) async {
    for (final o in await call()) {
      if (o.id == id) return o;
    }
    throw const DomainFailure(code: 'OFFER_NOT_FOUND', message: 'Offre introuvable.');
  }
}

/// Création ou modification d'une offre (administrateur).
class SaveOffer {
  const SaveOffer(this._repository);
  final PackageRepository _repository;

  Future<PackageOffer> call(OfferDraft draft, {String? offerId}) {
    final name = draft.name.trim();
    if (name.isEmpty || name.length > maxOfferNameLength) {
      throw _invalid('name', 'Nom obligatoire ($maxOfferNameLength caractères au maximum).');
    }
    if (draft.drivingMinutes < minOfferMinutes || draft.drivingMinutes > maxMinutes) {
      throw _invalid('drivingMinutes', 'Entre $minOfferMinutes et $maxMinutes minutes.');
    }
    if (draft.validityDays < 1 || draft.validityDays > maxOfferValidityDays) {
      throw _invalid('validityDays', 'Entre 1 et $maxOfferValidityDays jours.');
    }
    if (draft.mockExams < 0 || draft.mockExams > maxOfferMockExams) {
      throw _invalid('mockExams', 'Entre 0 et $maxOfferMockExams.');
    }
    return offerId == null ? _repository.createOffer(draft) : _repository.updateOffer(offerId, draft);
  }
}

class GetPackagesOverview {
  const GetPackagesOverview(this._repository);
  final PackageRepository _repository;

  Future<Paged<PackageOverviewItem>> call({PackageAlert? alert, int page = 0, int size = 20}) =>
      _repository.overview(alert: alert, page: page, size: size);
}

class GetStudentPackages {
  const GetStudentPackages(this._repository);
  final PackageRepository _repository;

  Future<List<StudentPackage>> call(String studentId) => _repository.studentPackages(studentId);

  Future<List<LedgerEntry>> ledger({required String studentId, required String packageId}) =>
      _repository.ledger(studentId: studentId, packageId: packageId);
}

/// Attribution d'un forfait : un seul forfait actif par élève (le serveur refuse sinon).
class AssignPackage {
  const AssignPackage(this._repository);
  final PackageRepository _repository;

  Future<StudentPackage> call({required String studentId, required String offerId, DateTime? startsOn}) =>
      _repository.assign(studentId: studentId, offerId: offerId, startsOn: startsOn);
}

class ExtendPackage {
  const ExtendPackage(this._repository);
  final PackageRepository _repository;

  Future<StudentPackage> call(StudentPackage package, {required DateTime newExpiresOn, required String reason}) {
    _requireReason(reason);
    if (!newExpiresOn.isAfter(package.expiresOn)) {
      throw _invalid('newExpiresOn', 'La nouvelle date doit être après le ${package.expiresOn}.');
    }
    return _repository.extend(
        studentId: package.studentId, packageId: package.id, newExpiresOn: newExpiresOn, reason: reason.trim());
  }
}

/// Ajustement manuel : motif obligatoire, tracé dans l'audit (§3.3.2).
///
/// Garder la même [idempotencyKey] si l'appel est relancé (réseau coupé) : le serveur
/// n'appliquera pas l'ajustement deux fois. Nouvelle clé pour un nouvel ajustement.
class AdjustPackageMinutes {
  const AdjustPackageMinutes(this._repository);
  final PackageRepository _repository;

  Future<StudentPackage> call(StudentPackage package,
      {required int minutes, required String reason, required String idempotencyKey}) {
    if (minutes == 0) throw _invalid('minutes', 'Ajustement nul.');
    if (minutes.abs() > maxMinutes) throw _invalid('minutesRange', '$maxMinutes minutes au maximum.');
    _requireReason(reason);
    return _repository.adjust(
      studentId: package.studentId,
      packageId: package.id,
      minutes: minutes,
      reason: reason.trim(),
      idempotencyKey: idempotencyKey,
    );
  }

  /// UUID v4 aléatoire, à créer une fois par ajustement saisi.
  static String newIdempotencyKey([Random? random]) {
    final r = random ?? Random.secure();
    final b = List<int>.generate(16, (_) => r.nextInt(256));
    b[6] = (b[6] & 0x0f) | 0x40;
    b[8] = (b[8] & 0x3f) | 0x80;
    final h = b.map((x) => x.toRadixString(16).padLeft(2, '0')).join();
    return '${h.substring(0, 8)}-${h.substring(8, 12)}-${h.substring(12, 16)}-${h.substring(16, 20)}-${h.substring(20)}';
  }
}

void _requireReason(String reason) {
  final length = reason.trim().length;
  if (length < 3 || length > maxReasonLength) throw _invalid('reason', 'Motif obligatoire (3 à $maxReasonLength caractères).');
}

DomainFailure _invalid(String field, String message) =>
    DomainFailure(code: 'VALIDATION_FAILED', message: message, fields: {field: message});
