package com.edudrive.fleet.application.port;

import java.time.Instant;
import java.util.Optional;

/** Contrat météo utilisé par la communication. Les adaptateurs peuvent fournir des données simulées ou réelles. */
public interface WeatherPort {
    Optional<WeatherSnapshot> current(String area);
    record WeatherSnapshot(String area,String condition,double temperatureC,Instant observedAt){}
}
