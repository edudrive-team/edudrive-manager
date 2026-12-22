package com.edudrive.booking.domain.port;

import com.edudrive.booking.domain.model.*;
import java.time.OffsetDateTime;
import java.util.*;

public interface LessonRepository {
  Optional<Lesson> find(UUID id);

  Optional<Lesson> findForUpdate(UUID id);

  Lesson save(Lesson model);

  List<Lesson> search(
      OffsetDateTime start, OffsetDateTime end, UUID student, UUID instructor, UUID vehicle);

  boolean hasRunningLesson(UUID student, UUID instructor, UUID vehicle, UUID excluded);
}
