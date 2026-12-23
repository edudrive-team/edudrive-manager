import '../entities/booking_drafts.dart';
import '../entities/booking_models.dart';
import '../repositories/booking_repository.dart';

/// Une intention et sa clé restent identiques tant que l'utilisateur réessaie la même commande.
class ReserveLesson {
  ReserveLesson(this.repository, this.draft, this.commandKey);
  final BookingRepository repository;
  final BookingDraft draft;
  final String commandKey;
  Future<Lesson> call() => repository.create(draft, commandKey);
}
