package com.edudrive.planning.domain.port;

import com.edudrive.planning.domain.model.InstructorPeriod;
import java.time.OffsetDateTime;
import java.util.*;

public interface InstructorPeriodRepository {
  Optional<InstructorPeriod> find(UUID id);

  Optional<InstructorPeriod> findForUpdate(UUID id);

  InstructorPeriod save(InstructorPeriod p);

  List<InstructorPeriod> search(OffsetDateTime start, OffsetDateTime end, UUID instructor);
}
