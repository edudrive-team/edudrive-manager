package com.edudrive.security;

import jakarta.servlet.DispatcherType;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.UserAccounts;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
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
@EnableConfigurationProperties({
  JwtProperties.class,
  LoginProperties.class,
  CodeProperties.class,
  TotpProperties.class
})
public class SecurityConfig {

  @Bean
  SecurityFilterChain apiSecurity(
      HttpSecurity http, JwtService jwt, UserAccounts users, ObjectMapper json)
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
            new JwtAuthenticationFilter(jwt, users), UsernamePasswordAuthenticationFilter.class)
        .authorizeHttpRequests(
            a ->
                // Suite d'une réponse en flux (export ZIP) : les droits ont été vérifiés sur la
                // requête d'origine ; ce second passage n'a plus l'utilisateur et serait refusé.
                a.dispatcherTypeMatchers(DispatcherType.ASYNC)
                    .permitAll()
                    .requestMatchers("/api/v1/auth/**")
                    .permitAll()
                    // Le personnel se consulte à deux (choix du référent), l'administrateur seul le
                    // modifie, ainsi que le statut des comptes.
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/staff/**")
                    .hasAnyRole(UserRole.ADMIN.name(), UserRole.SECRETARY.name())
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/package-offers/**")
                    .hasAnyRole(UserRole.ADMIN.name(), UserRole.SECRETARY.name())
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/settings")
                    .hasAnyRole(UserRole.ADMIN.name(), UserRole.SECRETARY.name())
                    .requestMatchers(
                        "/api/v1/admin/settings",
                        "/api/v1/admin/staff/**",
                        "/api/v1/admin/accounts/**",
                        "/api/v1/admin/audit-logs/**",
                        "/api/v1/admin/erasure-requests/**",
                        "/api/v1/admin/license-categories/**",
                        "/api/v1/admin/package-offers/**")
                    .hasRole(UserRole.ADMIN.name())
                    .requestMatchers("/api/v1/admin/**")
                    .hasAnyRole(UserRole.ADMIN.name(), UserRole.SECRETARY.name())
                    .requestMatchers("/api/v1/me/**", "/api/v1/users/**")
                    .authenticated()
                    // Élèves en formation et personnel ; le statut de l'élève est vérifié par le
                    // service (403 STUDENT_NOT_ACTIVE).
                    .requestMatchers(HttpMethod.GET, "/api/v1/instructors")
                    .authenticated()
                    // M4 : M4RouteGuard détaille les rôles. Le catalogue de réservation reste ouvert aux
                    // élèves : sa règle doit précéder celles de la flotte.
                    .requestMatchers(HttpMethod.GET, "/api/fleet/catalog")
                    .authenticated()
                    .requestMatchers("/api/dashboard/**")
                    .hasAnyRole(UserRole.ADMIN.name(), UserRole.SECRETARY.name())
                    .requestMatchers(
                        "/api/fleet/**", "/api/notifications/**", "/api/communication/**")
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

  private static void write(
      ObjectMapper json, HttpServletResponse response, HttpStatus status, String code, String text)
      throws IOException {
    response.setStatus(status.value());
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding(StandardCharsets.UTF_8.name());
    json.writeValue(response.getWriter(), ApiError.of(code, text));
  }
}
