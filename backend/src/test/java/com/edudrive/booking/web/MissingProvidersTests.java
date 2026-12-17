package com.edudrive.booking.web;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.support.PostgresTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@org.springframework.context.annotation.Import(com.edudrive.booking.support.TestDatabaseGuard.class)
class MissingProvidersTests extends PostgresTestSupport {
  @Autowired MockMvc mvc;

  @Test
  void startsButRefusesBusinessCallsWithoutIdentityProvider() throws Exception {
    mvc.perform(get("/api/v1/lesson-types"))
        .andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.code").value("PROVIDER_UNAVAILABLE"));
  }

  @Test
  void swaggerRemainsAvailableWithoutBusinessProviders() throws Exception {
    mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
  }
}
