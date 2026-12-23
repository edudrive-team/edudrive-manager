package com.edudrive.planning.application.service;

import static com.edudrive.booking.domain.port.StudentAccess.Permission.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.domain.port.*;
import com.edudrive.planning.domain.port.RecommendationPreferences;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Classement déterministe et explicable ; il ne bloque aucune ressource. */
@Service
@Transactional(readOnly = true)
public class RecommendationService {
  public record Query(
      UUID studentId,
      UUID lessonTypeId,
      LocalDate fromDate,
      int days,
      List<UUID> instructorIds,
      List<UUID> vehicleIds,
      UUID preferredInstructorId,
      LocalTime preferredTime,
      int limit) {}

  public record Recommendation(
      PlanningService.Slot slot,
      int score,
      List<String> reasons,
      String ruleVersion,
      UUID meetingPlaceId,
      Double distanceKm) {}

  private final PlanningService planning;
  private final LessonRepository lessons;
  private final IntegrationGateway integrations;
  private final LessonTypeService types;
  private final BookingPolicy policy;
  private final ObjectProvider<RecommendationPreferences> preferences;

  public RecommendationService(
      PlanningService p,
      LessonRepository l,
      IntegrationGateway i,
      LessonTypeService t,
      BookingPolicy b,
      ObjectProvider<RecommendationPreferences> preferences) {
    planning = p;
    lessons = l;
    integrations = i;
    types = t;
    policy = b;
    this.preferences = preferences;
  }

  public List<Recommendation> recommend(UUID actor, Query q) {
    return calculate(actor, q, null);
  }

  public List<Recommendation> reassign(UUID actor, UUID lessonId, Query q) {
    integrations.permit(actor, ARBITRATE, null, null);
    var lesson = lessons.find(lessonId).orElseThrow(() -> BookingException.missing("Leçon"));
    if (!lesson.occupiesResources() || !lesson.getStartTime().isAfter(policy.now()))
      throw BookingException.conflict(
          "LESSON_CLOSED", "Seule une leçon affectée et future peut être réaffectée.");
    if (q == null
        || !lesson.getStudentId().equals(q.studentId())
        || !lesson.getLessonType().getId().equals(q.lessonTypeId()))
      throw BookingException.invalid("La recherche doit conserver l'élève et le type de la leçon.");
    return calculate(actor, q, lessonId);
  }

  private List<Recommendation> calculate(UUID actor, Query q, UUID excludedLesson) {
    if (q == null
        || q.studentId() == null
        || q.lessonTypeId() == null
        || q.fromDate() == null
        || q.days() < 1
        || q.days() > 7
        || q.limit() < 1
        || q.limit() > 50
        || q.instructorIds() == null
        || q.vehicleIds() == null
        || q.instructorIds().isEmpty()
        || q.vehicleIds().isEmpty()
        || q.instructorIds().size() > 5
        || q.vehicleIds().size() > 5
        || q.instructorIds().size() * q.vehicleIds().size() > 20
        || q.instructorIds().stream().anyMatch(Objects::isNull)
        || q.vehicleIds().stream().anyMatch(Objects::isNull))
      throw BookingException.invalid(
          "Recherche : 1 à 7 jours, 20 couples de ressources maximum, limite 1 à 50.");
    integrations.permit(actor, VIEW_CALENDAR, q.studentId(), null);
    var type = types.require(q.lessonTypeId());
    integrations.students().requireEligibleStudent(actor, q.studentId(), type.getLicenseCategory());
    if (excludedLesson == null
        && integrations.ledger().availableMinutes(q.studentId()) < type.getDurationMinutes())
      throw new BookingException(
          BookingException.Kind.INSUFFICIENT_BALANCE,
          "INSUFFICIENT_MINUTES",
          "Solde insuffisant pour cette leçon.");
    var history =
        lessons.search(policy.now().minusDays(90), policy.now(), q.studentId(), null, null).stream()
            .filter(l -> l.getStatus() == LessonStatus.COMPLETED)
            .sorted(Comparator.comparing(Lesson::getStartTime).reversed())
            .toList();
    UUID previous = history.isEmpty() ? null : history.get(0).getInstructorId();
    var source = preferences.getIfAvailable();
    var profile = source == null ? null : source.forStudent(q.studentId());
    List<Recommendation> result = new ArrayList<>();
    for (int day = 0; day < q.days(); day++)
      for (UUID instructor : new LinkedHashSet<>(q.instructorIds()))
        for (UUID vehicle : new LinkedHashSet<>(q.vehicleIds())) {
          try {
            for (var slot :
                excludedLesson == null
                    ? planning.slots(
                        actor,
                        q.fromDate().plusDays(day),
                        instructor,
                        q.lessonTypeId(),
                        null,
                        q.studentId(),
                        vehicle)
                    : planning.reassignmentSlots(
                        actor,
                        q.fromDate().plusDays(day),
                        instructor,
                        q.lessonTypeId(),
                        q.studentId(),
                        vehicle,
                        excludedLesson)) {
              int score = 0;
              List<String> reasons = new ArrayList<>();
              if (instructor.equals(q.preferredInstructorId())) {
                score += 40;
                reasons.add("Moniteur préféré (+40)");
              }
              if (instructor.equals(previous)) {
                score += 30;
                reasons.add("Continuité avec la dernière séance (+30)");
              }
              var local = slot.startTime().atZoneSameInstant(policy.zone());
              if (q.preferredTime() != null
                  && Math.abs(Duration.between(q.preferredTime(), local.toLocalTime()).toMinutes())
                      <= 30) {
                score += 20;
                reasons.add("Horaire préféré à 30 minutes près (+20)");
              }
              long habits =
                  history.stream()
                      .filter(
                          l -> {
                            var h = l.getStartTime().atZoneSameInstant(policy.zone());
                            return h.getDayOfWeek() == local.getDayOfWeek()
                                && Math.abs(h.getHour() - local.getHour()) <= 1;
                          })
                      .count();
              if (habits > 0) {
                int weight = (int) Math.min(10, habits * 2);
                score += weight;
                reasons.add("Habitude observée sur 90 jours (+" + weight + ")");
              }

              if (!history.isEmpty()) {
                long gap =
                    Math.max(
                        0,
                        Duration.between(history.get(0).getEndTime(), slot.startTime()).toDays());
                int continuity = (int) Math.max(0, 15 - gap);
                score += continuity;
                reasons.add(
                    "Intervalle depuis la dernière séance : "
                        + gap
                        + " jours (+"
                        + continuity
                        + ")");
              }
              UUID place = null;
              Double distance = null;
              if (profile != null) {
                if (instructor.equals(profile.referenceInstructorId())) {
                  score += 35;
                  reasons.add("Moniteur référent M1 (+35)");
                }
                if (profile.usualWindows() != null
                    && profile.usualWindows().stream()
                        .anyMatch(
                            w ->
                                w.day() == local.getDayOfWeek()
                                    && !local.toLocalTime().isBefore(w.from())
                                    && !slot.endTime()
                                        .atZoneSameInstant(policy.zone())
                                        .toLocalTime()
                                        .isAfter(w.to()))) {
                  score += 15;
                  reasons.add("Disponibilité habituelle déclarée (+15)");
                }
                var meeting =
                    profile.meetingPointsByInstructor() == null
                        ? null
                        : profile.meetingPointsByInstructor().get(instructor);
                if (meeting != null
                    && meeting.placeId() != null
                    && meeting.distanceKm() != null
                    && Double.isFinite(meeting.distanceKm())
                    && meeting.distanceKm() >= 0) {
                  place = meeting.placeId();
                  distance = meeting.distanceKm();
                  int proximity = (int) Math.max(0, 15 - Math.floor(distance));
                  score += proximity;
                  reasons.add(
                      "Proximité du rendez-vous : " + distance + " km (+" + proximity + ")");
                }
              }
              if (distance == null) reasons.add("Proximité non évaluée : localisation absente");
              reasons.add("Départage par date, moniteur et véhicule");
              result.add(
                  new Recommendation(slot, score, List.copyOf(reasons), "M2-1", place, distance));
            }
          } catch (BookingException error) {
            if (error.getKind() != BookingException.Kind.CONFLICT
                && error.getKind() != BookingException.Kind.FORBIDDEN) throw error;
          }
        }
    return result.stream()
        .sorted(
            Comparator.comparingInt(Recommendation::score)
                .reversed()
                .thenComparing(r -> r.slot().startTime())
                .thenComparing(r -> r.slot().instructorId())
                .thenComparing(r -> r.slot().vehicleId()))
        .limit(q.limit())
        .toList();
  }
}
