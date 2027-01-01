package com.edudrive.fleet;

import com.edudrive.fleet.infrastructure.OpenMeteoWeatherAdapter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

/** Essai facultatif auprès du service météo réel. */
@EnabledIfEnvironmentVariable(named = "EDUDRIVE_TEST_WEATHER_LIVE", matches = "true")
class OpenMeteoLiveTest {
    @Test void returnsCurrentWeatherForCasablanca() {
        var snapshot = new OpenMeteoWeatherAdapter(new ObjectMapper()).current("Casablanca");
        assertTrue(snapshot.isPresent(), "Open-Meteo doit retourner une observation");
        assertTrue(Double.isFinite(snapshot.orElseThrow().temperatureC()));
    }
}
