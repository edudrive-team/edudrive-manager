import 'package:flutter/foundation.dart';

import '../../../auth/domain/entities/paged.dart';

/// Liste paginée : comme `StudentSearchController`, un résultat ancien ne remplace jamais une
/// recherche plus récente.
class PagedController<T> extends ChangeNotifier {
  PagedController(this._fetch);
  final Future<Paged<T>> Function(int page) _fetch;

  List<T> items = const [];
  int total = 0;
  bool loading = false, loadingMore = false;
  Object? error;
  int _page = 0, _generation = 0;
  bool _disposed = false;

  bool get hasMore => items.length < total;

  Future<void> reload() async {
    final generation = ++_generation;
    loading = true;
    loadingMore = false;
    error = null;
    _notify();
    await _load(generation, 0, const []);
  }

  Future<void> loadMore() async {
    if (loading || loadingMore || !hasMore) return;
    loadingMore = true;
    error = null;
    _notify();
    await _load(_generation, _page + 1, items);
  }

  Future<void> _load(int generation, int page, List<T> before) async {
    Object? failure;
    Paged<T>? result;
    try {
      result = await _fetch(page);
    } catch (e) {
      failure = e;
    }
    if (_disposed || generation != _generation) return;
    if (result != null) {
      items = [...before, ...result.items];
      total = result.total;
      _page = page;
    }
    error = failure;
    loading = loadingMore = false;
    _notify();
  }

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
