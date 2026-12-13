package com.edudrive.fleet.application.port;

import java.time.Instant;
import java.util.Optional;

public interface WeatherPort {
    Optional<WeatherSnapshot> current(String area);
    record WeatherSnapshot(String area,String condition,double temperatureC,Instant observedAt){}
}
