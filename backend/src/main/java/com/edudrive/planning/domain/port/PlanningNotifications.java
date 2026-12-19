package com.edudrive.planning.domain.port;

import com.edudrive.planning.domain.model.AdvancedPlanning.Event;
import java.util.*;

/** Contrat intermodules M4 : livraison au moins une fois, dédoublonnage sur event.id. */
public interface PlanningNotifications {
  List<Event> pending(int limit);

  void acknowledge(UUID eventId);
}
