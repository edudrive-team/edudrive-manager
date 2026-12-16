package com.edudrive.planning.domain.port;

import java.time.*;
import java.util.*;

/**
 * Lecture optionnelle M1 : données consenties, lieux gérés par l'auto-école, jamais de GPS inventé.
 */
public interface RecommendationPreferences {
  record UsualWindow(DayOfWeek day, LocalTime from, LocalTime to) {}

  record MeetingPoint(UUID placeId, Double distanceKm) {}

  record Preferences(
      UUID referenceInstructorId,
      List<UsualWindow> usualWindows,
      Map<UUID, MeetingPoint> meetingPointsByInstructor) {}

  Preferences forStudent(UUID studentId);
}
