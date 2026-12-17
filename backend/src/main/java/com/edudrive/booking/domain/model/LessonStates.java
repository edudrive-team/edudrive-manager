package com.edudrive.booking.domain.model;

/** Sept comportements simples, sans multiplier les classes d'état. */
public enum LessonStates implements LessonState {
  REQUESTED {
    public boolean allows(LessonStatus n) {
      return n == LessonStatus.SCHEDULED || n == LessonStatus.CANCELLED;
    }
  },
  SCHEDULED {
    public boolean allows(LessonStatus n) {
      return n == LessonStatus.CONFIRMED || n == LessonStatus.CANCELLED;
    }
  },
  CONFIRMED {
    public boolean allows(LessonStatus n) {
      return n == LessonStatus.IN_PROGRESS
          || n == LessonStatus.CANCELLED
          || n == LessonStatus.ABSENT;
    }
  },
  IN_PROGRESS {
    public boolean allows(LessonStatus n) {
      return n == LessonStatus.COMPLETED;
    }
  },
  COMPLETED,
  CANCELLED,
  ABSENT;

  public boolean allows(LessonStatus n) {
    return false;
  }

  public static LessonState of(LessonStatus s) {
    return valueOf(s.name());
  }
}
