package com.edudrive.booking.application.service;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.*;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/** Absence de fournisseur = erreur explicite, jamais un accord implicite en production. */
@Component
public class IntegrationGateway {
  private final ObjectProvider<StudentAccess> students;
  private final ObjectProvider<PackageLedger> ledgers;
  private final ObjectProvider<FleetEligibility> fleets;

  public IntegrationGateway(
      ObjectProvider<StudentAccess> s,
      ObjectProvider<PackageLedger> l,
      ObjectProvider<FleetEligibility> f) {
    students = s;
    ledgers = l;
    fleets = f;
  }

  public StudentAccess students() {
    var p = students.getIfAvailable();
    if (p == null) throw BookingException.unavailable("M1 StudentAccess");
    return p;
  }

  public PackageLedger ledger() {
    var p = ledgers.getIfAvailable();
    if (p == null) throw BookingException.unavailable("M1 PackageLedger");
    return p;
  }

  public FleetEligibility fleet() {
    var p = fleets.getIfAvailable();
    if (p == null) throw BookingException.unavailable("M4 FleetEligibility");
    return p;
  }

  public void permit(
      UUID actor, StudentAccess.Permission permission, UUID student, UUID instructor) {
    if (actor == null)
      throw new BookingException(
          BookingException.Kind.UNAUTHENTICATED,
          "AUTHENTICATION_REQUIRED",
          "Authentification obligatoire.");
    students().requirePermission(actor, permission, student, instructor);
  }
}
