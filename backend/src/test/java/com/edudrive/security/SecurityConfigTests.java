package com.edudrive.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import static org.mockito.Mockito.when;

import com.edudrive.users.domain.model.LoginGuard;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.RolePermissions;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Optional;
import java.security.Principal;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

/** Règles d'accès vérifiées sur un contrôleur factice, sans base de données. */
@WebMvcTest(controllers = SecurityConfigTests.Probe.class)
@Import({SecurityConfig.class, JwtService.class, SecurityConfigTests.Support.class})
class SecurityConfigTests {
  @RestController
  static class Probe {
    @RequestMapping({
      "/api/v1/auth/probe",
      "/api/v1/admin/probe",
      "/api/v1/me/probe",
      "/api/v1/lessons/probe"
    })
    String name(Principal principal) {
      return principal == null ? "anonyme" : principal.getName();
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
  @Autowired PasswordEncoder passwords;

  /** Le filtre relit le compte : ici sans base, la réponse est simulée. */
  @MockitoBean UserAccounts users;
  @MockitoBean RolePermissions permissions;

  private final UUID id = UUID.randomUUID();

  private void stored(UserRole role, UserStatus status) {
    when(users.findById(id))
        .thenReturn(
            Optional.of(
                new UserAccount(
                    id, "x@test", null, "h", "A", "B", role, status, LoginGuard.CLEAR, 0)));
  }

  private String bearer(UserRole role) {
    stored(role, UserStatus.ACTIVE);
    return "Bearer " + jwt.createAccessToken(new AuthenticatedUser(id, role));
  }

  @Test
  void authIsPublicAndNeedsNoCsrfToken() throws Exception {
    mvc.perform(post("/api/v1/auth/probe")).andExpect(status().isOk());
  }

  @Test
  void protectedPathsAnswer401WithCommonErrorFormat() throws Exception {
    for (String path : new String[] {"/api/v1/admin/probe", "/api/v1/me/probe"})
      mvc.perform(get(path))
          .andExpect(status().isUnauthorized())
          .andExpect(header().string("WWW-Authenticate", "Bearer"))
          .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"))
          .andExpect(jsonPath("$.fields").isMap());
  }

  @ParameterizedTest
  @EnumSource(UserRole.class)
  void adminAreaIsReservedToAdminAndSecretary(UserRole role) throws Exception {
    boolean allowed = role == UserRole.ADMIN || role == UserRole.SECRETARY;
    var result =
        mvc.perform(get("/api/v1/admin/probe").header("Authorization", bearer(role)))
            .andExpect(status().is(allowed ? 200 : 403));
    if (!allowed) result.andExpect(jsonPath("$.code").value("FORBIDDEN"));
  }

  @ParameterizedTest
  @EnumSource(UserRole.class)
  void principalNameIsTheUserUuid(UserRole role) throws Exception {
    mvc.perform(get("/api/v1/me/probe").header("Authorization", bearer(role)))
        .andExpect(status().isOk())
        .andExpect(content().string(id.toString()));
    mvc.perform(get("/api/v1/lessons/probe").header("Authorization", bearer(role)))
        .andExpect(content().string(id.toString()));
  }

  @Test
  void invalidTokenIsAnonymous() throws Exception {
    mvc.perform(get("/api/v1/me/probe").header("Authorization", "Bearer faux"))
        .andExpect(status().isUnauthorized());
    mvc.perform(get("/api/v1/lessons/probe").header("Authorization", "Bearer faux"))
        .andExpect(content().string("anonyme"));
  }

  /** Contrat des tests de M2 : MockMvc.principal() doit traverser la chaîne de sécurité. */
  @Test
  void servletPrincipalReachesOtherModulesButNeverOpensProtectedPaths() throws Exception {
    mvc.perform(get("/api/v1/lessons/probe").principal(() -> id.toString()))
        .andExpect(content().string(id.toString()));
    mvc.perform(get("/api/v1/admin/probe").principal(() -> id.toString()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void passwordsAreHashedWithBcrypt() {
    String hash = passwords.encode("Secret123!");
    assertThat(hash).startsWith("$2a$12$").doesNotContain("Secret123!");
    assertThat(passwords.matches("Secret123!", hash)).isTrue();
    assertThat(passwords.matches("secret123!", hash)).isFalse();
  }

  @ParameterizedTest
  @EnumSource(
      value = UserStatus.class,
      names = {"PENDING", "DISABLED", "LOCKED"})
  void validTokenOfAnInactiveAccountIsAnonymous(UserStatus status) throws Exception {
    String token = bearer(UserRole.ADMIN);
    stored(UserRole.ADMIN, status);
    mvc.perform(get("/api/v1/me/probe").header("Authorization", token))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void roleComesFromTheDatabaseNotFromTheToken() throws Exception {
    String token = bearer(UserRole.ADMIN);
    stored(UserRole.STUDENT, UserStatus.ACTIVE);
    mvc.perform(get("/api/v1/admin/probe").header("Authorization", token))
        .andExpect(status().isForbidden());
    when(users.findById(id)).thenReturn(Optional.empty());
    mvc.perform(get("/api/v1/me/probe").header("Authorization", token))
        .andExpect(status().isUnauthorized());
  }
}
