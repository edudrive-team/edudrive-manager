package com.edudrive.booking.domain.port;

import com.edudrive.booking.domain.model.*;
import java.util.*;

public interface LessonTypeRepository {
  Optional<LessonType> find(UUID id);

  List<LessonType> findAll();

  LessonType save(LessonType model);
}
