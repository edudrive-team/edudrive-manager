package com.edudrive.planning.application.service;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.planning.domain.port.*;
import java.time.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class PracticalExamQueries implements PracticalExamSchedule {
  private final AdvancedPlanningRepository repository;

  public PracticalExamQueries(AdvancedPlanningRepository repository) {
    this.repository = repository;
  }

  public List<CandidateSession> forStudent(UUID student, OffsetDateTime start, OffsetDateTime end) {
    if (student == null
        || start == null
        || end == null
        || !end.isAfter(start)
        || Duration.between(start, end).compareTo(Duration.ofDays(31)) > 0)
      throw BookingException.invalid("Élève et période de 31 jours maximum obligatoires.");
    List<CandidateSession> result = new ArrayList<>();
    for (var session : repository.sessions(start, end))
      for (var registration : repository.registrations(session.id()))
        if (registration.studentId().equals(student))
          result.add(
              new CandidateSession(
                  session.id(),
                  registration.id(),
                  student,
                  session.startTime(),
                  session.endTime(),
                  session.status(),
                  registration.status()));
    return List.copyOf(result);
  }
}
