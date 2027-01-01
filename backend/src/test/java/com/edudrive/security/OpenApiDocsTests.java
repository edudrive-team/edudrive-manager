package com.edudrive.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** Documentation Swagger des routes M1 : complète, et le bouton « Authorize » s'applique partout. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class OpenApiDocsTests extends PostgresTestSupport {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private JsonNode docs() throws Exception {
    return json.readTree(mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
        .andReturn().getResponse().getContentAsString());
  }

  @Test
  void everyM1RouteIsDocumented() throws Exception {
    JsonNode paths = docs().get("paths");
    assertThat(paths.fieldNames()).toIterable().contains(
        "/api/v1/auth/login", "/api/v1/auth/oauth/google", "/api/v1/auth/login/totp", "/api/v1/auth/totp/enrollment",
        "/api/v1/auth/refresh", "/api/v1/me", "/api/v1/me/package", "/api/v1/me/personal-data",
        "/api/v1/me/erasure-request", "/api/v1/admin/students", "/api/v1/admin/staff",
        "/api/v1/admin/packages", "/api/v1/admin/audit-logs", "/api/v1/admin/settings",
        "/api/v1/admin/erasure-requests/{id}/approve", "/api/v1/school", "/api/v1/instructors");
  }

  @Test
  void protectedRoutesDeclareTheBearerTokenAndPublicOnesDoNot() throws Exception {
    JsonNode docs = docs();
    assertThat(docs.at("/components/securitySchemes/bearerAuth/scheme").asText()).isEqualTo("bearer");
    List<String> missing = new ArrayList<>();
    docs.get("paths").fields().forEachRemaining(path -> {
      String p = path.getKey();
      boolean isProtected = p.startsWith("/api/v1/admin/") || p.startsWith("/api/v1/me") || p.startsWith("/api/v1/users/") || p.equals("/api/v1/instructors");
      if (!isProtected) return;
      path.getValue().fields().forEachRemaining(op -> {
        if (!op.getValue().path("security").toString().contains("bearerAuth")) missing.add(op.getKey() + " " + p);
      });
    });
    assertThat(missing).as("routes protégées sans bearerAuth").isEmpty();
    assertThat(docs.at("/paths/~1api~1v1~1auth~1login/post").has("security")).isFalse();
  }
}
