package com.edudrive.security;

import jakarta.servlet.DispatcherType;
import com.edudrive.users.domain.model.Permission;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.RolePermissions;
import com.edudrive.users.domain.port.UserAccounts;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderNotFoundException;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManagers;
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
      HttpSecurity http,
      JwtService jwt,
      UserAccounts users,
      RolePermissions permissions,
      ObjectMapper json)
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
            new JwtAuthenticationFilter(jwt, users, permissions),
            UsernamePasswordAuthenticationFilter.class)
        .authorizeHttpRequests(
            a ->
                // Suite d'une réponse en flux (export ZIP) : les droits ont été vérifiés sur la
                // requête d'origine ; ce second passage n'a plus l'utilisateur et serait refusé.
                a.dispatcherTypeMatchers(DispatcherType.ASYNC)
                    .permitAll()
                    .requestMatchers("/api/v1/auth/**")
                    .permitAll()
                    // Distribuer les droits reste lié au rôle : aucun droit accordé ne permet d'en
                    // accorder d'autres.
                    .requestMatchers("/api/v1/admin/roles/**")
                    .hasRole(UserRole.ADMIN.name())
                    // Ne vise que des comptes administrateur.
                    .requestMatchers("/api/v1/admin/accounts/*/totp/**")
                    .access(
                        AuthorizationManagers.allOf(
                            AuthorityAuthorizationManager.hasRole(UserRole.ADMIN.name()),
                            AuthorityAuthorizationManager.hasAuthority(
                                Permission.ACCOUNT_MANAGE.name())))
                    // Droits par rôle (role_permissions) ; modifier permet aussi de lire.
                    .requestMatchers("/api/v1/admin/accounts/**")
                    .hasAuthority(Permission.ACCOUNT_MANAGE.name())
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/staff/**")
                    .hasAnyAuthority(any(Permission.STAFF_READ, Permission.STAFF_MANAGE))
                    .requestMatchers("/api/v1/admin/staff/**")
                    .hasAuthority(Permission.STAFF_MANAGE.name())
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/package-offers/**")
                    .hasAnyAuthority(
                        any(
                            Permission.PACKAGE_READ,
                            Permission.PACKAGE_ADJUST,
                            Permission.OFFER_MANAGE))
                    .requestMatchers("/api/v1/admin/package-offers/**")
                    .hasAuthority(Permission.OFFER_MANAGE.name())
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/settings")
                    .hasAnyAuthority(any(Permission.SETTINGS_READ, Permission.SETTINGS_EDIT))
                    .requestMatchers(
                        "/api/v1/admin/settings", "/api/v1/admin/license-categories/**")
                    .hasAuthority(Permission.SETTINGS_EDIT.name())
                    .requestMatchers("/api/v1/admin/audit-logs/**")
                    .hasAuthority(Permission.AUDIT_READ.name())
                    .requestMatchers("/api/v1/admin/erasure-requests/**")
                    .hasAuthority(Permission.ERASURE_MANAGE.name())
                    .requestMatchers(
                        HttpMethod.GET,
                        "/api/v1/admin/packages",
                        "/api/v1/admin/students/*/packages/**")
                    .hasAnyAuthority(any(Permission.PACKAGE_READ, Permission.PACKAGE_ADJUST))
                    .requestMatchers("/api/v1/admin/students/*/packages/**")
                    .hasAuthority(Permission.PACKAGE_ADJUST.name())
                    .requestMatchers(HttpMethod.GET, "/api/v1/admin/students/**")
                    .hasAnyAuthority(any(Permission.STUDENT_READ, Permission.STUDENT_MANAGE))
                    .requestMatchers("/api/v1/admin/students/**")
                    .hasAuthority(Permission.STUDENT_MANAGE.name())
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

  private static String[] any(Permission... permissions) {
    return Arrays.stream(permissions).map(Permission::name).toArray(String[]::new);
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
