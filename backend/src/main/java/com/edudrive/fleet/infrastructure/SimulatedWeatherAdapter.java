package com.edudrive.fleet.infrastructure;

import com.edudrive.fleet.application.port.WeatherPort;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import java.time.Instant;
import java.util.Optional;

/**
 * Infrastructure adapter that supplies a replaceable external capability for the fleet module.
 */
@Component @Profile("!weather-live")
public class SimulatedWeatherAdapter implements WeatherPort {
    public Optional<WeatherSnapshot> current(String area){return Optional.of(new WeatherSnapshot(area,"CLEAR",22.0,Instant.now()));}
}
