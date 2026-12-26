package com.edudrive.planning.application.service;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.booking.domain.port.ResourceLocks;
import com.edudrive.planning.domain.model.AdvancedPlanning.Receipt;
import com.edudrive.planning.domain.port.AdvancedPlanningRepository;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

/** Un reçu est écrit dans la même transaction que tous les effets de la commande. */
@Component
public class AdvancedCommands {
  private final AdvancedPlanningRepository repository;
  private final ResourceLocks locks;

  public AdvancedCommands(AdvancedPlanningRepository repository, ResourceLocks locks) {
    this.repository = repository;
    this.locks = locks;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public UUID execute(
      UUID actor, UUID key, String operation, Object payload, Supplier<UUID> action) {
    if (key == null) throw BookingException.invalid("Idempotency-Key obligatoire.");
    locks.lock("advanced-command:" + key);
    String fp;
    try {
      fp =
          HexFormat.of()
              .formatHex(
                  MessageDigest.getInstance("SHA-256")
                      .digest(String.valueOf(payload).getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
    var receipt = repository.receipt(key);
    if (receipt.isPresent()) {
      var r = receipt.get();
      if (!r.actorId().equals(actor)
          || !r.operation().equals(operation)
          || !r.fingerprint().equals(fp))
        throw BookingException.conflict(
            "IDEMPOTENCY_CONFLICT", "Cette clé possède déjà un autre contenu.");
      return r.resultId();
    }
    UUID id = action.get();
    repository.receipt(key, new Receipt(actor, operation, fp, id));
    return id;
  }
}
