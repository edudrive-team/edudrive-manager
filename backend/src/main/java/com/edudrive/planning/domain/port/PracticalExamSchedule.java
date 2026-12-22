package com.edudrive.planning.domain.port;

import java.time.OffsetDateTime;
import java.util.*;

/** Lecture intermodules pour M3 : identifiants de planification, sans résultat pédagogique. */
public interface PracticalExamSchedule {
  record CandidateSession(
      UUID sessionId,
      UUID registrationId,
      UUID studentId,
      OffsetDateTime startTime,
      OffsetDateTime endTime,
      String sessionStatus,
      String registrationStatus) {}

  List<CandidateSession> forStudent(UUID student, OffsetDateTime start, OffsetDateTime end);
}
