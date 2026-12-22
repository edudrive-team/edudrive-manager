package com.edudrive.booking.domain.model;

/** State : le comportement de transition dépend de l'état courant. */
public interface LessonState {
  boolean allows(LessonStatus target);
}
