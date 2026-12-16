package com.edudrive.planning.infrastructure.realtime;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.planning.application.service.FlashReleaseProcessor;
import com.edudrive.planning.infrastructure.persistence.FlashReleaseJournal.Released;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.*;

@Component
public class FlashReleaseDispatcher {
  private static final Logger LOG = LoggerFactory.getLogger(FlashReleaseDispatcher.class);
  private final FlashReleaseProcessor processor;

  public FlashReleaseDispatcher(FlashReleaseProcessor processor) {
    this.processor = processor;
  }

  @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
  public void released(Released event) {
    attempt(event.id());
  }

  @Scheduled(
      initialDelayString = "${edudrive.planning.flash-scan-delay-ms:60000}",
      fixedDelayString = "${edudrive.planning.flash-scan-delay-ms:60000}")
  public void retry() {
    processor.pending().forEach(this::attempt);
  }

  private void attempt(UUID id) {
    try {
      processor.process(id);
    } catch (Exception error) {
      String code = error instanceof BookingException b ? b.getCode() : "RETRY_REQUIRED";
      try {
        processor.failure(id, code);
      } catch (Exception storageError) {
        LOG.warn("Reprise flash différée : journal temporairement indisponible.");
      }
    }
  }
}
