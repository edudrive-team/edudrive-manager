import 'package:flutter/foundation.dart';

import '../../../administration/domain/entities/accounts.dart';
import '../../../administration/domain/usecases/administration_usecases.dart';
import '../../domain/entities/package_entities.dart';
import '../../domain/usecases/package_usecases.dart';

/// Forfait d'un élève vu par le secrétariat : historique, registre, attribution et ajustement.
class StudentPackageController extends ChangeNotifier {
  StudentPackageController({
    required this.studentId,
    required this._getStudent,
    required this._packages,
    required this._assign,
    required this._adjust,
    required this._extend,
  });

  final String studentId;
  final GetStudent _getStudent;
  final GetStudentPackages _packages;
  final AssignPackage _assign;
  final AdjustPackageMinutes _adjust;
  final ExtendPackage _extend;

  StudentAccount? student;

  /// Forfaits de l'élève, le plus récent d'abord.
  List<StudentPackage> packages = const [];
  List<LedgerEntry> ledger = const [];
  bool loading = false;
  Object? error;

  /// Attribution ou ajustement en cours.
  bool busy = false;

  /// Ajustement saisi mais pas encore confirmé par le serveur : même saisie, même clé.
  ({String key, int minutes, String reason})? _pendingAdjustment;

  int _generation = 0;
  bool _disposed = false;

  /// Forfait en cours (actif), ou null : il faut en attribuer un.
  StudentPackage? get current => packages.where((p) => p.status == PackageStatus.active).firstOrNull;

  /// Forfait affiché et ajustable : l'actif, sinon le plus récent (un forfait épuisé se recrédite).
  StudentPackage? get latest => current ?? packages.firstOrNull;

  bool get canAssign => current == null;

  bool get canAdjust => latest != null && latest!.status != PackageStatus.cancelled;

  /// Un forfait expiré ou épuisé peut aussi être prolongé ; pas un forfait annulé.
  bool get canExtend => canAdjust;

  List<StudentPackage> get previous => [
        for (final p in packages)
          if (p.id != latest?.id) p,
      ];

  Future<void> load() async {
    final generation = ++_generation;
    loading = true;
    error = null;
    _notify();
    try {
      final s = await _getStudent(studentId);
      final list = await _packages(studentId);
      final shown = list.where((p) => p.status == PackageStatus.active).firstOrNull ?? list.firstOrNull;
      final entries = shown == null ? const <LedgerEntry>[] : await _packages.ledger(studentId: studentId, packageId: shown.id);
      if (_stale(generation)) return;
      student = s;
      packages = list;
      ledger = entries;
    } catch (e) {
      if (_stale(generation)) return;
      error = e;
    }
    loading = false;
    _notify();
  }

  /// Attribue l'offre et recharge. Vrai si appliqué, faux si une action était déjà en cours ;
  /// un refus du domaine ou du serveur est relancé à l'appelant.
  Future<bool> assign({required String offerId, DateTime? startsOn}) =>
      _run(() => _assign(studentId: studentId, offerId: offerId, startsOn: startsOn));

  /// Ajustement motivé : [minutes] positif pour créditer, négatif pour retirer.
  ///
  /// Un nouvel essai de la même saisie (réseau coupé, réponse perdue) reprend la même clé
  /// d'idempotence : le serveur ne l'appliquera pas deux fois. Une saisie différente est un
  /// nouvel ajustement, avec une nouvelle clé.
  Future<bool> adjust({required int minutes, required String reason}) {
    final package = latest;
    if (package == null || busy) return Future.value(false);
    final trimmed = reason.trim();
    final pending = _pendingAdjustment;
    final key = pending != null && pending.minutes == minutes && pending.reason == trimmed
        ? pending.key
        : AdjustPackageMinutes.newIdempotencyKey();
    _pendingAdjustment = (key: key, minutes: minutes, reason: trimmed);
    return _run(() async {
      final result = await _adjust(package, minutes: minutes, reason: trimmed, idempotencyKey: key);
      _pendingAdjustment = null;
      return result;
    });
  }

  /// Prolonge le forfait affiché jusqu'à [newExpiresOn], avec un motif (tracé dans l'audit).
  /// La date doit suivre l'expiration actuelle : le domaine refuse sinon.
  Future<bool> extend({required DateTime newExpiresOn, required String reason}) {
    final package = latest;
    if (package == null || busy) return Future.value(false);
    return _run(() => _extend(package, newExpiresOn: newExpiresOn, reason: reason));
  }

  /// Saisie abandonnée : le prochain ajustement aura une nouvelle clé.
  void cancelAdjustment() => _pendingAdjustment = null;

  Future<bool> _run(Future<StudentPackage> Function() action) async {
    if (busy) return false;
    busy = true;
    _notify();
    try {
      await action();
    } finally {
      busy = false;
      _notify();
    }
    await load();
    return true;
  }

  bool _stale(int generation) => _disposed || generation != _generation;

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
