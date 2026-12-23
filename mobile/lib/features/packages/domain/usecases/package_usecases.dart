import 'dart:math';

import '../../../auth/domain/entities/failure.dart';
import '../../../auth/domain/entities/paged.dart';
import '../entities/package_entities.dart';
import '../repositories/package_repository.dart';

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
}

/// Création ou modification d'une offre (administrateur).
class SaveOffer {
  const SaveOffer(this._repository);
  final PackageRepository _repository;

  Future<PackageOffer> call(OfferDraft draft, {String? offerId}) {
    if (draft.name.trim().isEmpty) throw _invalid('name', 'Nom obligatoire.');
    if (draft.drivingMinutes < 30) throw _invalid('drivingMinutes', '30 minutes minimum.');
    if (draft.validityDays < 1) throw _invalid('validityDays', 'Au moins un jour.');
    if (draft.mockExams < 0) throw _invalid('mockExams', 'Nombre négatif interdit.');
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
    if (reason.trim().length < 3) throw _invalid('reason', 'Motif obligatoire (3 caractères minimum).');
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
    if (reason.trim().length < 3) throw _invalid('reason', 'Motif obligatoire (3 caractères minimum).');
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

DomainFailure _invalid(String field, String message) =>
    DomainFailure(code: 'VALIDATION_FAILED', message: message, fields: {field: message});
