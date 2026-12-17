package com.edudrive.booking.domain.port;

import java.util.UUID;

public interface ResourceLocks {
  void lock(String key);

  default void resources(UUID student, UUID instructor, UUID vehicle) {
    java.util.stream.Stream.of(
            student == null ? null : "student:" + student,
            instructor == null ? null : "instructor:" + instructor,
            vehicle == null ? null : "vehicle:" + vehicle)
        .filter(java.util.Objects::nonNull)
        .sorted()
        .forEach(this::lock);
  }
}
