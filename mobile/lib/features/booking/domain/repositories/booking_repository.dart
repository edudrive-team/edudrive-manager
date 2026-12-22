import '../entities/booking_models.dart';
import '../entities/booking_drafts.dart';

abstract interface class BookingRepository {
  Future<List<LessonType>> types();
  Future<LessonType> saveType({
    String? id,
    required String name,
    required String category,
    required int duration,
  });
  Future<List<Slot>> slots(SlotQuery query);
  Future<List<Recommendation>> recommendations(
    RecommendationQuery query, {
    String? lessonId,
  });
  Future<List<Lesson>> lessons(CalendarQuery query);
  Future<Lesson> lesson(String id);
  Future<Lesson> create(BookingDraft draft, String commandKey);
  Future<Lesson> edit(LessonEdit edit, String commandKey);
  Future<ChangeRequest> requestChange(LessonEdit edit, String commandKey);
  Future<List<ChangeRequest>> pendingChanges();
  Future<ChangeRequest> decide(
    String id,
    bool accepted,
    String reason,
    String commandKey,
  );
  Future<Lesson> claimFlash(
    String id,
    String studentId,
    bool consent,
    String commandKey,
  );
}
