import 'package:flutter/foundation.dart';

import '../../../auth/domain/entities/user_role.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/usecases/administration_usecases.dart';

/// Recherche paginée des élèves (secrétariat et admin), via [SearchStudents].
///
/// Comme l'[AsyncController] de M2 : un résultat ancien ne remplace jamais une recherche
/// plus récente (frappe rapide, filtre changé pendant un chargement).
class StudentSearchController extends ChangeNotifier {
  StudentSearchController(this._search, {this.pageSize = 20});

  final SearchStudents _search;
  final int pageSize;

  String text = '';
  StudentStatus? status;
  List<StudentAccount> items = const [];
  int total = 0;
  bool loading = false;
  bool loadingMore = false;
  Object? error;

  int _page = 0;
  int _generation = 0;
  bool _disposed = false;

  bool get hasMore => items.length < total;

  /// Nouvelle recherche depuis la première page.
  Future<void> search({String? text, StudentStatus? status, bool clearStatus = false}) async {
    if (text != null) this.text = text.trim();
    if (status != null || clearStatus) this.status = status;
    final generation = ++_generation;
    loading = true;
    loadingMore = false;
    error = null;
    _notify();
    try {
      final page = await _search(_query(0));
      if (_stale(generation)) return;
      items = page.items;
      total = page.total;
      _page = 0;
    } catch (e) {
      if (_stale(generation)) return;
      error = e;
    }
    loading = false;
    _notify();
  }

  /// Page suivante, ajoutée à la liste ; ignorée si une recherche est en cours.
  Future<void> loadMore() async {
    if (loading || loadingMore || !hasMore) return;
    final generation = _generation;
    loadingMore = true;
    _notify();
    try {
      final page = await _search(_query(_page + 1));
      if (_stale(generation)) return;
      items = [...items, ...page.items];
      total = page.total;
      _page++;
    } catch (e) {
      if (_stale(generation)) return;
      error = e;
    }
    loadingMore = false;
    _notify();
  }

  StudentSearch _query(int page) =>
      StudentSearch(text: text.isEmpty ? null : text, status: status, page: page, size: pageSize);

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
