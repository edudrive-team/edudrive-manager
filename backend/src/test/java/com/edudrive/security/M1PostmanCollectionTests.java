package com.edudrive.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/** La collection Postman de M1 suit l'API : aucune route M1 oubliée, aucune route inventée. */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import(TestDatabaseGuard.class)
class M1PostmanCollectionTests extends PostgresTestSupport {
  /** Variable Postman ; celles en {{$...}} sont fournies par Postman. */
  private static final Pattern VARIABLE = Pattern.compile("\\{\\{([^}]+)}}");

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private JsonNode collection;
  private final List<JsonNode> requests = new ArrayList<>();

  @BeforeEach
  void read() throws Exception {
    collection = json.readTree(Path.of("..", "postman", "m1-auth-admin.postman_collection.json").toFile());
    for (var folder : collection.get("item")) folder.get("item").forEach(r -> requests.add(r.get("request")));
  }

  /** « GET /api/v1/admin/students/{} » : même écriture pour {id} et {{studentId}}. */
  private static String route(String method, String path) {
    return method.toUpperCase() + " " + path.replaceAll("\\{\\{?[^}]+}}?", "{}");
  }

  @Test
  void collectionAndApiHaveTheSameM1Routes() throws Exception {
    var documented = new TreeSet<String>();
    var all = new TreeSet<String>();
    json.readTree(mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString())
        .get("paths")
        .fields()
        .forEachRemaining(
            path ->
                path.getValue()
                    .fields()
                    .forEachRemaining(
                        op -> {
                          String route = route(op.getKey(), path.getKey());
                          all.add(route);
                          if (op.getValue().path("tags").path(0).asText().startsWith("M1 - ")) documented.add(route);
                        }));
    var present = new TreeSet<String>();
    for (var r : requests) {
      String path = r.at("/url/raw").asText().replace("{{baseUrl}}", "").replaceFirst("\\?.*", "");
      if (path.startsWith("/api/"))
        present.add(route(r.get("method").asText(), path.replaceFirst("(license-categories)/[A-Z]$", "$1/{code}")));
    }
    assertThat(documented).isNotEmpty();
    assertThat(present).as("routes M1 absentes de la collection").containsAll(documented);
    assertThat(all).as("routes de la collection inconnues de l'API").containsAll(present);
  }

  @Test
  void bodiesAreJsonAndVariablesAreDeclared() throws Exception {
    var declared = new TreeSet<String>();
    collection.get("variable").forEach(v -> declared.add(v.get("key").asText()));
    for (var r : requests) {
      var used = VARIABLE.matcher(r.toString());
      while (used.find())
        if (!used.group(1).startsWith("$")) assertThat(declared).contains(used.group(1));
      String body = r.at("/body/raw").asText();
      if (!body.isEmpty())
        assertThat(json.readTree(VARIABLE.matcher(body).replaceAll("0")).isObject()).as(body).isTrue();
    }
  }
}
