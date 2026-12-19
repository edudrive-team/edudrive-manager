package com.edudrive.planning;

import com.edudrive.booking.domain.model.BookingException;
import com.edudrive.planning.domain.port.ExamReadiness;
import com.edudrive.planning.domain.port.RecommendationPreferences;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

@TestConfiguration(proxyBeanMethods = false)
public class AdvancedTestProviders {
  public static final class Readiness implements ExamReadiness {
    public final Map<UUID, Assessment> assessments = new ConcurrentHashMap<>();
    public final Set<UUID> unavailable = ConcurrentHashMap.newKeySet();

    public Assessment assess(UUID student, String category) {
      if (unavailable.contains(student)) throw BookingException.unavailable("M3 en maintenance");
      return assessments.getOrDefault(student, new Assessment(true, null));
    }
  }

  public static final class Preferences implements RecommendationPreferences {
    public final Map<UUID, RecommendationPreferences.Preferences> profiles =
        new ConcurrentHashMap<>();

    public RecommendationPreferences.Preferences forStudent(UUID student) {
      return profiles.get(student);
    }
  }

  @Bean
  Readiness readiness() {
    return new Readiness();
  }

  @Bean
  Preferences preferences() {
    return new Preferences();
  }
}
