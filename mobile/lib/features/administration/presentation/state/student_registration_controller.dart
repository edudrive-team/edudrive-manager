import 'package:flutter/foundation.dart';

import '../../../auth/domain/entities/failure.dart';
import '../../../auth/presentation/widgets/m1_widgets.dart';
import '../../domain/entities/accounts.dart';
import '../../domain/usecases/administration_usecases.dart';

/// Inscription d'un élève au guichet, via [RegisterStudentAtDesk] (compte actif tout de suite).
class StudentRegistrationController extends ChangeNotifier {
  StudentRegistrationController(this._register);

  final RegisterStudentAtDesk _register;

  bool busy = false;

  /// Refus global (réseau, conflit...) affiché au-dessus du bouton : clé de traduction
  /// (préfixe `m1.`, voir [isTranslationKey]) ou message rédigé par le serveur.
  String? error;

  /// Erreurs par champ, avec les noms de l'API (`email`, `phone`, `initialPassword`...) ;
  /// mêmes valeurs que [error].
  Map<String, String> fieldErrors = const {};

  static bool isTranslationKey(String value) => value.startsWith('m1.');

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
        'CONTACT_REQUIRED' => const {'email': 'm1.error.contactRequired', 'phone': 'm1.error.contactRequired'},
        'WEAK_PASSWORD' => const {'initialPassword': 'm1.error.weakPassword'},
        // Règle connue : message traduit sous le champ ; sinon celui du serveur.
        _ => {for (final f in e.fields.entries) f.key: failureKey(e) ?? f.value},
      };
      error = fieldErrors.isEmpty ? _message(e) : null;
      _notify();
      return null;
    }
  }

  static String _message(DomainFailure e) =>
      e.isConflict ? 'm1.error.accountExists' : failureKey(e) ?? e.message;

  void _notify() {
    if (!_disposed) notifyListeners();
  }

  @override
  void dispose() {
    _disposed = true;
    super.dispose();
  }
}
