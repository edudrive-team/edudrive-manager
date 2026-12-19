import 'package:flutter/foundation.dart';

/// Un résultat ancien ne peut pas remplacer une recherche plus récente.
class AsyncController<T> extends ChangeNotifier {
  T? data;
  Object? error;
  bool loading = false;
  int _generation = 0;
  bool _disposed = false;
  Future<void> load(Future<T> Function() fetch) async {
    final generation = ++_generation;
    loading = true;
    error = null;
    notifyListeners();
    try {
      final result = await fetch();
      if (_disposed || generation != _generation) return;
      data = result;
    } catch (failure) {
      if (_disposed || generation != _generation) return;
      error = failure;
    }
    if (!_disposed && generation == _generation) {
      loading = false;
      notifyListeners();
    }
  }

  @override
  void dispose() {
    _disposed = true;
    _generation++;
    super.dispose();
  }
}
