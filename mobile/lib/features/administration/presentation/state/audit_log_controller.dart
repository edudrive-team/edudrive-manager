import 'package:flutter/foundation.dart';

import '../../domain/entities/audit.dart';
import '../../domain/usecases/administration_usecases.dart';

/// Journal d'audit (admin) : filtres, pages successives et valeurs proposées, via [BrowseAuditLog].
class AuditLogController extends ChangeNotifier {
  AuditLogController(this._audit, {AuditFilter initial = const AuditFilter(), this.pageSize = 20})
      : filter = _withPage(initial, 0, pageSize);

  final BrowseAuditLog _audit;
  final int pageSize;

  AuditFilter filter;
  AuditFacets? facets;
  List<AuditRecord> items = const [];
  int total = 0;
  bool loading = false;
  bool loadingMore = false;
  Object? error;

  int _generation = 0;
  bool _disposed = false;

  bool get hasMore => items.length < total;

  bool get filtered =>
      filter.module != null ||
      filter.action != null ||
      filter.entityId != null ||
      filter.entityType != null ||
      filter.actorId != null ||
      filter.from != null ||
      filter.to != null;

  /// Premier chargement : valeurs des filtres (facultatives) et première page.
  Future<void> start() async {
    _loadFacets();
    await apply(filter);
  }

  Future<void> _loadFacets() async {
    try {
      facets = await _audit.facets();
      _notify();
    } catch (_) {
      // Sans valeurs proposées, le journal reste consultable sans filtre par liste.
    }
  }

  /// Nouveau filtre, depuis la première page. La date de fin avant le début est refusée par le domaine.
  Future<void> apply(AuditFilter next) async {
    filter = _withPage(next, 0, pageSize);
    final generation = ++_generation;
    loading = true;
    loadingMore = false;
    error = null;
    _notify();
    try {
      final page = await _audit(filter);
      if (_stale(generation)) return;
      items = page.items;
      total = page.total;
    } catch (e) {
      if (_stale(generation)) return;
      items = const [];
      total = 0;
      error = e;
    }
    loading = false;
    _notify();
  }

  Future<void> reload() => apply(filter);

  Future<void> loadMore() async {
    if (loading || loadingMore || !hasMore) return;
    final generation = _generation;
    final next = _withPage(filter, filter.page + 1, pageSize);
    loadingMore = true;
    _notify();
    try {
      final page = await _audit(next);
      if (_stale(generation)) return;
      filter = next;
      items = [...items, ...page.items];
      total = page.total;
    } catch (e) {
      if (_stale(generation)) return;
      error = e;
    }
    loadingMore = false;
    _notify();
  }

  static AuditFilter _withPage(AuditFilter f, int page, int size) => AuditFilter(
        from: f.from,
        to: f.to,
        actorId: f.actorId,
        module: f.module,
        action: f.action,
        entityType: f.entityType,
        entityId: f.entityId,
        page: page,
        size: size,
      );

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

/// Copie d'un filtre avec des champs remplacés ; `clear*` remet un champ à null.
AuditFilter changeFilter(
  AuditFilter f, {
  String? module,
  bool clearModule = false,
  String? action,
  bool clearAction = false,
  DateTime? from,
  DateTime? to,
  bool clearDates = false,
  bool clearEntity = false,
}) =>
    AuditFilter(
      from: clearDates ? null : from ?? f.from,
      to: clearDates ? null : to ?? f.to,
      actorId: f.actorId,
      module: clearModule ? null : module ?? f.module,
      action: clearAction ? null : action ?? f.action,
      entityType: clearEntity ? null : f.entityType,
      entityId: clearEntity ? null : f.entityId,
      size: f.size,
    );
