package com.edudrive.planning.domain.port;

import com.edudrive.planning.domain.model.AdvancedPlanning.*;
import java.time.OffsetDateTime;
import java.util.*;

public interface AdvancedPlanningRepository {
  Optional<WaitEntry> waitEntry(UUID id);

  List<WaitEntry> waitEntries(UUID student);

  void insert(WaitEntry entry);

  void waitStatus(UUID id, String status);

  Optional<Flash> flash(UUID id, boolean lock);

  void insert(Flash flash);

  void flashStatus(UUID id, String status, UUID lesson);

  List<Flash> flashes(UUID student, OffsetDateTime now);

  void invite(Invitation invitation);

  List<Invitation> invitations(UUID flash);

  Optional<Session> session(UUID id, boolean lock);

  void insert(Session session);

  void update(Session session);

  List<Session> sessions(OffsetDateTime start, OffsetDateTime end);

  Optional<Registration> registration(UUID id);

  List<Registration> registrations(UUID session);

  void insert(Registration registration);

  void cancelRegistration(UUID id);

  Optional<Receipt> receipt(UUID key);

  void receipt(UUID key, Receipt receipt);

  void event(Event event);
}
