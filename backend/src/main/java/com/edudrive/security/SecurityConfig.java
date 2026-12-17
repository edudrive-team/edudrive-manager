package com.edudrive.security;

import com.edudrive.users.domain.model.UserRole;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/** API sans session : chaque requête prouve son identité par un jeton d'accès. */
@Configuration
@EnableConfigurationProperties(JwtProperties.class)
public class SecurityConfig {

  @Bean
  SecurityFilterChain apiSecurity(HttpSecurity http, JwtService jwt, ObjectMapper json)
      throws Exception {
    return http
        // Pas de cookie de session, donc pas de surface CSRF.
        .csrf(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .formLogin(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        // Sinon Spring Security masque le Principal servlet, dont celui de MockMvc.principal() (M2).
        // JwtAuthenticationFilter expose lui-même l'utilisateur authentifié.
        .servletApi(AbstractHttpConfigurer::disable)
        .addFilterBefore(
            new JwtAuthenticationFilter(jwt), UsernamePasswordAuthenticationFilter.class)
        .authorizeHttpRequests(
            a ->
                a.requestMatchers("/api/v1/auth/**")
                    .permitAll()
                    .requestMatchers("/api/v1/admin/**")
                    .hasAnyRole(UserRole.ADMIN.name(), UserRole.SECRETARY.name())
                    .requestMatchers("/api/v1/me/**")
                    .authenticated()
                    // Les modules de M2 renvoient eux-mêmes 401/403 ; Swagger reste public.
                    .anyRequest()
                    .permitAll())
        .exceptionHandling(
            e ->
                e.authenticationEntryPoint(
                        (request, response, error) -> {
                          response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
                          write(
                              json,
                              response,
                              HttpStatus.UNAUTHORIZED,
                              "AUTHENTICATION_REQUIRED",
                              "Authentification obligatoire.");
                        })
                    .accessDeniedHandler(
                        (request, response, error) ->
                            write(
                                json,
                                response,
                                HttpStatus.FORBIDDEN,
                                "FORBIDDEN",
                                "Droits insuffisants.")))
        .build();
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder(12);
  }

  /** La connexion passe par le module auth ; évite aussi le compte par défaut de Spring Boot. */
  @Bean
  AuthenticationManager noDefaultAuthentication() {
    return authentication -> {
      throw new ProviderNotFoundException("Utiliser /api/v1/auth.");
    };
  }

  /** Même forme {code, message, fields} que les erreurs de M2 : un seul format pour le mobile. */
  private static void write(
      ObjectMapper json, HttpServletResponse response, HttpStatus status, String code, String text)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    json.writeValue(
        response.getWriter(), Map.of("code", code, "message", text, "fields", Map.of()));
  }
}
