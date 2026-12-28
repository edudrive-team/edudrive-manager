package com.edudrive.fleet.infrastructure;

import com.edudrive.fleet.application.port.WeatherPort;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Conditions actuelles fournies par Open-Meteo pour une ville. */
@Component
@Profile("weather-live")
public class OpenMeteoWeatherAdapter implements WeatherPort {
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    public OpenMeteoWeatherAdapter(ObjectMapper json) { this.json = json; }
    @Override
    public Optional<WeatherSnapshot> current(String area) {
        if (area == null || area.isBlank() || area.length() > 100) return Optional.empty();
        try {
            var search = get("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" +
                URLEncoder.encode(area.trim(), StandardCharsets.UTF_8));
            var place = search.path("results").path(0);
            if (!place.has("latitude") || !place.has("longitude")) return Optional.empty();
            var forecast = get("https://api.open-meteo.com/v1/forecast?timezone=GMT&current=temperature_2m,weather_code&latitude=" +
                place.path("latitude").asText() + "&longitude=" + place.path("longitude").asText()).path("current");
            if (!forecast.has("temperature_2m") || !forecast.has("weather_code")) return Optional.empty();
            int code = forecast.path("weather_code").asInt();
            String condition = code >= 95 ? "THUNDERSTORM" : code == 45 || code == 48 ? "FOG" :
                code == 65 || code == 67 || code == 75 || code == 82 || code == 86 ? "SEVERE_PRECIPITATION" :
                code >= 51 ? "PRECIPITATION" : code >= 2 ? "CLOUDY" : "CLEAR";
            var observed = LocalDateTime.parse(forecast.path("time").asText()).toInstant(ZoneOffset.UTC);
            return Optional.of(new WeatherSnapshot(place.path("name").asText(area), condition,
                forecast.path("temperature_2m").asDouble(), observed));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Optional.empty();
        } catch (Exception e) {
            return Optional.empty();
        }
    }
    private com.fasterxml.jackson.databind.JsonNode get(String url) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException("Météo indisponible");
        return json.readTree(response.body());
    }
}
