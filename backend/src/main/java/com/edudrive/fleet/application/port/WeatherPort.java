package com.edudrive.fleet.application.port;

import java.time.Instant;
import java.util.Optional;

/**
 * Port contract that lets the fleet module use an external capability without depending on its implementation.
 */
public interface WeatherPort {
    Optional<WeatherSnapshot> current(String area);
    record WeatherSnapshot(String area,String condition,double temperatureC,Instant observedAt){}
}
