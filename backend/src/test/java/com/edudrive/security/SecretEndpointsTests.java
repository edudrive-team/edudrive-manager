package com.edudrive.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.edudrive.booking.support.PostgresTestSupport;
import com.edudrive.booking.support.TestDatabaseGuard;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.Map;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Inventaire des endpoints M1 qui reçoivent un mot de passe ou un code. Un nouvel endpoint fait échouer ce
 * test tant que sa limite d'essais n'a pas été choisie, testée et déclarée ici.
 */
@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@Import(TestDatabaseGuard.class)
class SecretEndpointsTests extends PostgresTestSupport {
  private static final Pattern SECRET =
      Pattern.compile("(?i).*(password|passcode|totp|otp|pin).*|code|confirmation");

  private static final String ACCOUNT = "compteur commun du compte";
  private static final String CODE = "essais par code et envois limités";
  private static final String NONE = "ne vérifie aucun secret devinable";

  private static final Map<String, String> LIMITS =
      Map.ofEntries(
          Map.entry("POST /api/v1/auth/login", ACCOUNT),
          Map.entry("POST /api/v1/auth/login/totp", ACCOUNT),
          Map.entry("POST /api/v1/auth/totp/enrollment/confirm", ACCOUNT),
          Map.entry("POST /api/v1/auth/activate/link", ACCOUNT),
          Map.entry("PUT /api/v1/me", ACCOUNT),
          Map.entry("PUT /api/v1/me/password", ACCOUNT),
          Map.entry("POST /api/v1/me/totp/recovery-codes", ACCOUNT),
          Map.entry("POST /api/v1/auth/activate", CODE),
          Map.entry("POST /api/v1/auth/password-reset/confirm", CODE),
          Map.entry("POST /api/v1/me/contacts/{type}/confirm", CODE),
          Map.entry("POST /api/v1/admin/students/{id}/contacts/{type}/confirm", CODE),
          Map.entry("POST /api/v1/admin/staff/{id}/contacts/{type}/confirm", CODE),
          // Mot de passe choisi, pas vérifié ; l'invitation est un jeton de 256 bits.
          Map.entry("POST /api/v1/auth/register", NONE),
          Map.entry("POST /api/v1/auth/invitation", NONE));

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  RequestMappingHandlerMapping mappings;

  @Test
  void everyEndpointReceivingAPasswordOrACodeHasADeclaredLimit() {
    var found = new TreeSet<String>();
    mappings
        .getHandlerMethods()
        .forEach(
            (route, handler) -> {
              String module = handler.getBeanType().getPackageName();
              if (!module.matches("com\\.edudrive\\.(auth|users|administration|packages)\\..*")) return;
              if (Arrays.stream(handler.getMethod().getParameters())
                  .flatMap(SecretEndpointsTests::inputs)
                  .noneMatch(name -> SECRET.matcher(name).matches())) return;
              for (var method : route.getMethodsCondition().getMethods())
                for (String path : route.getPatternValues()) found.add(method + " " + path);
            });
    assertThat(found).containsExactlyInAnyOrderElementsOf(LIMITS.keySet());
  }

  /** Champs du corps JSON, ou paramètre de formulaire. */
  private static Stream<String> inputs(Parameter p) {
    if (p.isAnnotationPresent(RequestBody.class) && p.getType().isRecord())
      return Arrays.stream(p.getType().getRecordComponents()).map(RecordComponent::getName);
    return p.isAnnotationPresent(RequestParam.class) ? Stream.of(p.getName()) : Stream.empty();
  }
}
