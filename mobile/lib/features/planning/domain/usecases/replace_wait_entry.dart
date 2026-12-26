import '../entities/planning_drafts.dart';
import '../entities/planning_models.dart';
import '../repositories/planning_repository.dart';

/// Le serveur n'a pas de PUT d'attente : remplacement explicite, avec deux clés stables.
/// L'interface avertit de la perte d'ancienneté et de la possibilité d'un échec entre les étapes.
class ReplaceWaitEntry {
  ReplaceWaitEntry(
    this.repository,
    this.oldId,
    this.draft,
    this.cancelKey,
    this.joinKey,
  );
  final PlanningRepository repository;
  final String oldId, cancelKey, joinKey;
  final WaitDraft draft;
  bool _cancelled = false;
  Future<WaitEntry> call() async {
    if (!_cancelled) {
      await repository.cancelWait(oldId, cancelKey);
      _cancelled = true;
    }
    return repository.join(draft, joinKey);
  }
}
