package com.edudrive.planning.domain.port;

import com.edudrive.booking.domain.model.Lesson;
import java.util.UUID;

/** Une annulation reste valide même si la diffusion de son créneau doit être reprise. */
public interface ReleasedSlots {
  void record(UUID actor, Lesson lesson);
}
