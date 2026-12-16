package com.edudrive.planning.infrastructure.realtime;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.*;

@Configuration
@EnableWebSocket
public class PlanningSocketConfiguration implements WebSocketConfigurer {
  private final PlanningSocket socket;
  private final String[] origins;

  public PlanningSocketConfiguration(
      PlanningSocket socket,
      @Value(
              "${edudrive.planning.websocket-origins:http://localhost:3000,http://localhost:5173,http://127.0.0.1:5173}")
          String origins) {
    this.socket = socket;
    this.origins =
        Arrays.stream(origins.split(","))
            .map(String::trim)
            .filter(s -> !s.isBlank())
            .toArray(String[]::new);
    if (Arrays.stream(this.origins).anyMatch(s -> s.contains("*")))
      throw new IllegalArgumentException("Une origine WebSocket explicite est obligatoire.");
  }

  public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
    registry.addHandler(socket, "/ws/planning").addInterceptors(socket).setAllowedOrigins(origins);
  }
}
