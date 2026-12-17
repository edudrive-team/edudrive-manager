package com.edudrive.booking.application.service;

import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.*;

@Configuration
public class BookingConfiguration {
  @Bean
  @ConditionalOnMissingBean(Clock.class)
  public Clock bookingClock() {
    return Clock.systemUTC();
  }
}
