package com.edudrive.planning.application.service;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.planning.domain.port.ExamReadiness;
import java.util.UUID;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

@Component
public class ReadinessGateway {
  private final ObjectProvider<ExamReadiness> providers;

  public ReadinessGateway(ObjectProvider<ExamReadiness> providers) {
    this.providers = providers;
  }

  public ExamReadiness.Assessment assess(UUID student, String category) {
    var provider = providers.getIfAvailable();
    if (provider == null) throw BookingException.unavailable("M3 ExamReadiness");
    var assessment = provider.assess(student, category);
    if (assessment == null)
      throw BookingException.unavailable("M3 ExamReadiness : réponse absente");
    return assessment;
  }
}
