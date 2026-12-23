import 'package:flutter/foundation.dart';

import '../../../booking/domain/entities/booking_models.dart';

/// Uniquement les reçus réellement retournés par le serveur, effacés au changement de compte.
class PlanningState extends ChangeNotifier {
  final List<ChangeRequest> _submitted = [];
  List<ChangeRequest> get submitted => List.unmodifiable(_submitted);
  void record(ChangeRequest request) {
    _submitted.removeWhere((r) => r.id == request.id);
    _submitted.add(request);
    notifyListeners();
  }

  final Set<String> _ignoredOffers = {};
  bool ignored(String id) => _ignoredOffers.contains(id);
  void ignoreOffer(String id) {
    _ignoredOffers.add(id);
    notifyListeners();
  }

  void clear() {
    _submitted.clear();
    _ignoredOffers.clear();
    notifyListeners();
  }
}
