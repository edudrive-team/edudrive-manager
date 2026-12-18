import 'dart:typed_data';

import '../../../booking/domain/entities/booking_drafts.dart';
import '../entities/planning_models.dart';
import '../entities/planning_drafts.dart';

abstract interface class PlanningRepository {
  Future<List<InstructorPeriod>> periods(CalendarQuery query);
  Future<InstructorPeriod> savePeriod(PeriodDraft draft, {String? id});
  Future<InstructorPeriod> cancelPeriod(String id);
  Future<InstructorPeriod> decideLeave(String id, bool accepted);
  Future<List<WaitEntry>> waitlist(String? studentId);
  Future<WaitEntry> join(WaitDraft draft, String commandKey);
  Future<WaitEntry> cancelWait(String id, String commandKey);
  Future<List<FlashOffer>> offers(String studentId);
  Future<FlashOffer> publishFlash(
    String typeId,
    String instructorId,
    String vehicleId,
    DateTime start,
    String commandKey,
  );
  Future<FlashOffer> cancelFlash(String id, String commandKey);
  Future<List<PracticalSession>> exams(CalendarQuery query);
  Future<PracticalSession> saveExam(
    ExamDraft draft,
    String commandKey, {
    String? id,
    int? version,
  });
  Future<PracticalSession> cancelExam(
    String id,
    int version,
    String commandKey,
  );
  Future<List<ExamRegistration>> registrations(String id, {String? studentId});
  Future<ExamRegistration> register(
    String id,
    String studentId,
    String commandKey,
  );
  Future<ExamRegistration> cancelRegistration(String id, String commandKey);
  Future<Uint8List> exportIcs(CalendarQuery query);
}
