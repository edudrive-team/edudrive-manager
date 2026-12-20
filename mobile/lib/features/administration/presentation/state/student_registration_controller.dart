import 'package:flutter/foundation.dart';

import '../../../auth/domain/entities/failure.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/usecases/administration_usecases.dart';

/// Inscription d'un élève au guichet, via [RegisterStudentAtDesk] (compte actif tout de suite).
class StudentRegistrationController extends ChangeNotifier {
  StudentRegistrationController(this._register);

  final RegisterStudentAtDesk _register;

  bool busy = false;

  /// Refus global (réseau, conflit...) affiché au-dessus du bouton.
  String? error;

  /// Erreurs par champ, avec les noms de l'API (`email`, `phone`, `initialPassword`...).
  Map<String, String> fieldErrors = const {};

  bool _disposed = false;

  /// Inscrit l'élève ; null en cas de refus (voir [error] et [fieldErrors]).
  /// Un second appel pendant l'envoi est ignoré : pas de double inscription.
  Future<StudentAccount?> submit(NewStudent student) async {
    if (busy) return null;
    busy = true;
    error = null;
    fieldErrors = const {};
    _notify();
    try {
      final created = await _register(student);
      busy = false;
      _notify();
      return created;
    } on DomainFailure catch (e) {
      busy = false;
      fieldErrors = switch (e.code) {
        'CONTACT_REQUIRED' => {'email': e.message, 'phone': e.message},
        'WEAK_PASSWORD' => {'initialPassword': e.message},
        _ => e.fields,
      };
      error = fieldErrors.isEmpty ? _message(e) : null;
      _notify();
      return null;
    }
  }

  static String _message(DomainFailure e) => switch (e) {
        DomainFailure(isNetwork: true) => 'Connexion impossible. Vérifiez le réseau puis réessayez.',
        DomainFailure(isConflict: true) => 'Un compte existe déjà avec cet email ou ce téléphone.',
        _ => e.message,
      };

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
