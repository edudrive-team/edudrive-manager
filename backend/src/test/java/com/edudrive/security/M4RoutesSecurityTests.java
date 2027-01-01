package com.edudrive.security;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.RolePermissions;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Règles de SecurityConfig sur les routes de M4, avec un contrôleur factice et sans base. Le détail
 * des rôles de la flotte appartient à M4RouteGuard.
 */
@WebMvcTest(controllers = M4RoutesSecurityTests.Probe.class)
@Import({SecurityConfig.class, JwtService.class, M4RoutesSecurityTests.Support.class})
class M4RoutesSecurityTests {
  @RestController
  static class Probe {
    @RequestMapping({
      "/api/dashboard/**",
      "/api/fleet/**",
      "/api/notifications/**",
      "/api/communication/**"
    })
    String ok() {
      return "ok";
    }
  }

  @TestConfiguration(proxyBeanMethods = false)
  @Import(Probe.class)
  static class Support {
    @Bean
    Clock clock() {
      return Clock.systemUTC();
    }
  }

  @Autowired MockMvc mvc;
  @Autowired JwtService jwt;
  @MockitoBean UserAccounts users;
  @MockitoBean RolePermissions permissions;

  private String bearer(UserRole role) {
    UUID id = UUID.randomUUID();
    when(users.findById(id))
        .thenReturn(
            Optional.of(
                new UserAccount(
                    id, "x@test", null, "h", "A", "B", role, UserStatus.ACTIVE, LoginGuard.CLEAR,
                    0)));
    return "Bearer " + jwt.createAccessToken(new AuthenticatedUser(id, role));
  }

  @ParameterizedTest(name = "anonyme : {0} {1}")
  @CsvSource({
    "GET, /api/fleet/catalog",
    "GET, /api/fleet/vehicles",
    "POST, /api/fleet/vehicles",
    "POST, /api/fleet/vehicles/1/incidents",
    "PATCH, /api/fleet/vehicles/1/status",
    "GET, /api/fleet/photos/1",
    "GET, /api/dashboard/fleet",
    "GET, /api/dashboard/reports",
    "GET, /api/notifications",
    "PUT, /api/notifications/preferences",
    "GET, /api/communication/alerts",
    "POST, /api/communication/announcements"
  })
  void anonymousGets401(String method, String path) throws Exception {
    mvc.perform(request(HttpMethod.valueOf(method), path))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
  }

  @ParameterizedTest
  @EnumSource(UserRole.class)
  void everyMemberReadsTheBookingCatalog(UserRole role) throws Exception {
    for (String path :
        new String[] {"/api/fleet/catalog", "/api/notifications", "/api/communication/alerts"})
      mvc.perform(request(HttpMethod.GET, path).header("Authorization", bearer(role)))
          .andExpect(status().isOk());
  }

  @ParameterizedTest
  @EnumSource(UserRole.class)
  void dashboardIsReservedToAdminAndSecretary(UserRole role) throws Exception {
    boolean allowed = role == UserRole.ADMIN || role == UserRole.SECRETARY;
    var result =
        mvc.perform(
                request(HttpMethod.GET, "/api/dashboard/fleet")
                    .header("Authorization", bearer(role)))
            .andExpect(status().is(allowed ? 200 : 403));
    if (!allowed) result.andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }
}
