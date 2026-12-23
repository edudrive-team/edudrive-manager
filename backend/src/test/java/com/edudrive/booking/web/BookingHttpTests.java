package com.edudrive.booking.web;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.edudrive.booking.application.service.*;
import com.edudrive.booking.domain.model.*;
import com.edudrive.booking.support.*;
import com.edudrive.booking.support.M2TestProviders.*;
import com.edudrive.planning.application.service.PlanningService;
import com.edudrive.planning.domain.model.InstructorPeriod;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
    properties =
        "spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:${POSTGRES_PORT:5432}/edudrive_test}")
@AutoConfigureMockMvc
@Import({M2TestProviders.class, com.edudrive.booking.support.TestDatabaseGuard.class})
class BookingHttpTests extends PostgresTestSupport {
  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired Identity identity;
  @Autowired Fleet fleet;
  @Autowired Ledger ledger;
  @Autowired MutableClock clock;
  @Autowired LessonTypeService types;
  @Autowired PlanningService planning;
  @Autowired BookingService bookings;
  UUID admin, student, instructor, vehicle;
  LessonType type;
  final OffsetDateTime start = OffsetDateTime.parse("2030-01-04T10:00:00Z");

  @BeforeEach
  void prepare() {
    clock.set(Instant.parse("2030-01-01T00:00:00Z"));
    admin = identity.register(Role.ADMIN);
    student = identity.register(Role.STUDENT);
    instructor = identity.register(Role.INSTRUCTOR);
    vehicle = fleet.register();
    ledger.credit(student, 600);
    type = types.create(admin, "Ville", "B", 60);
    planning.create(
        admin, instructor, start, start.plusHours(8), InstructorPeriod.Kind.AVAILABLE, null);
  }

  Map<String, Object> body() {
    return Map.of(
        "lessonTypeId",
        type.getId(),
        "studentId",
        student,
        "startTime",
        start.toString(),
        "instructorId",
        instructor,
        "vehicleId",
        vehicle,
        "confirm",
        true);
  }

  Lesson reserve() {
    return bookings.create(
        student, UUID.randomUUID(), type.getId(), student, start, instructor, vehicle, true, false);
  }

  @Test
  void createsBookingAsDto() throws Exception {
    mvc.perform(
            post("/api/v1/bookings")
                .principal(() -> student.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content(json.writeValueAsString(body())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.status").value("CONFIRMED"))
        .andExpect(jsonPath("$.lessonType.durationMinutes").value(60))
        .andExpect(jsonPath("$.version").isNumber());
  }

  @Test
  void rejectsInvalidDto() throws Exception {
    mvc.perform(
            post("/api/v1/bookings")
                .principal(() -> student.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content("{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
  }

  @Test
  void requiresCommandKey() throws Exception {
    mvc.perform(
            post("/api/v1/bookings")
                .principal(() -> student.toString())
                .contentType("application/json")
                .content(json.writeValueAsString(body())))
        .andExpect(status().isBadRequest());
  }

  @Test
  void requiresAuthenticatedPrincipal() throws Exception {
    mvc.perform(get("/api/v1/lesson-types").header("X-Actor-Id", admin.toString()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  void bodyActorCannotGrantPermissions() throws Exception {
    mvc.perform(
            post("/api/v1/lesson-types")
                .principal(() -> student.toString())
                .contentType("application/json")
                .content(
                    json.writeValueAsString(
                        Map.of(
                            "name",
                            "Nuit",
                            "licenseCategory",
                            "B",
                            "durationMinutes",
                            60,
                            "actorId",
                            admin))))
        .andExpect(status().isForbidden());
  }

  @Test
  void returns404ForMissingLesson() throws Exception {
    mvc.perform(get("/api/v1/lessons/" + UUID.randomUUID()).principal(() -> admin.toString()))
        .andExpect(status().isNotFound());
  }

  @Test
  void returnsConflictOnOverlappingBooking() throws Exception {
    reserve();
    mvc.perform(
            post("/api/v1/bookings")
                .principal(() -> student.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content(json.writeValueAsString(body())))
        .andExpect(status().isConflict());
  }

  @Test
  void returns422ForInsufficientBalance() throws Exception {
    reserve();
    var next = new HashMap<>(body());
    next.put("startTime", start.plusHours(2).toString());
    // Épuiser le disponible sans modifier le solde du fournisseur dans le code de production.
    var another = identity.register(Role.STUDENT);
    ledger.credit(another, 0);
    next.put("studentId", another);
    mvc.perform(
            post("/api/v1/bookings")
                .principal(() -> another.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content(json.writeValueAsString(next)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.code").value("INSUFFICIENT_MINUTES"));
  }

  @Test
  void returnsConflictOnStaleVersion() throws Exception {
    var l = reserve();
    clock.set(start.toInstant());
    mvc.perform(
            post("/api/v1/lessons/" + l.getId() + "/starts")
                .principal(() -> instructor.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content("{\"expectedVersion\":99}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("STALE_VERSION"));
  }

  @Test
  void rejectsForbiddenTransitions() throws Exception {
    var l = reserve();
    mvc.perform(
            post("/api/v1/lessons/" + l.getId() + "/completions")
                .principal(() -> instructor.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("expectedVersion", l.getVersion()))))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.code").value("INVALID_TRANSITION"));
  }

  @Test
  void readsOwnLessonAndRefusesForeignStudent() throws Exception {
    var l = reserve();
    mvc.perform(get("/api/v1/lessons/" + l.getId()).principal(() -> student.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.studentId").value(student.toString()));
    var stranger = identity.register(Role.STUDENT);
    mvc.perform(get("/api/v1/lessons/" + l.getId()).principal(() -> stranger.toString()))
        .andExpect(status().isForbidden());
  }

  @Test
  void globalCalendarRequiresGlobalPermissionEvenWhenFiltered() throws Exception {
    mvc.perform(
            get("/api/v1/calendars/global")
                .principal(() -> student.toString())
                .param("start", start.toString())
                .param("end", start.plusDays(1).toString())
                .param("instructorId", instructor.toString()))
        .andExpect(status().isForbidden());
  }

  @Test
  void exposesDailyAndWeeklyCalendars() throws Exception {
    reserve();
    for (String path : List.of("/api/v1/calendars/daily", "/api/v1/calendars/weekly"))
      mvc.perform(
              get(path)
                  .principal(() -> student.toString())
                  .param("date", start.toLocalDate().toString())
                  .param("studentId", student.toString()))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$[0].status").value("CONFIRMED"));
  }

  @Test
  void exposesCalculatedSlots() throws Exception {
    mvc.perform(
            get("/api/v1/slots")
                .principal(() -> student.toString())
                .param("date", start.toLocalDate().toString())
                .param("lessonTypeId", type.getId().toString())
                .param("instructorId", instructor.toString())
                .param("studentId", student.toString()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].instructorId").value(instructor.toString()));
  }

  @Test
  void exposesLeaveApproval() throws Exception {
    var requested =
        mvc.perform(
                post("/api/v1/leave-requests")
                    .principal(() -> instructor.toString())
                    .contentType("application/json")
                    .content(
                        json.writeValueAsString(
                            Map.of(
                                "instructorId",
                                instructor,
                                "startTime",
                                start.plusDays(2).toString(),
                                "endTime",
                                start.plusDays(3).toString(),
                                "reason",
                                "Congé"))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.status").value("PENDING"))
            .andReturn();
    var id = json.readTree(requested.getResponse().getContentAsString()).get("id").asText();
    mvc.perform(
            post("/api/v1/leave-requests/" + id + "/decisions")
                .principal(() -> admin.toString())
                .contentType("application/json")
                .content("{\"accepted\":true}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("APPROVED"));
  }

  @Test
  void rejectsMalformedUuidAndEnum() throws Exception {
    mvc.perform(get("/api/v1/lessons/not-a-uuid").principal(() -> admin.toString()))
        .andExpect(status().isBadRequest());
    var l = reserve();
    mvc.perform(
            post("/api/v1/lessons/" + l.getId() + "/cancellations")
                .principal(() -> student.toString())
                .header("Idempotency-Key", UUID.randomUUID())
                .contentType("application/json")
                .content("{\"expectedVersion\":1,\"reason\":\"UNKNOWN\"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void swaggerDocumentsBusinessEndpointsAndBearerRequirement() throws Exception {
    var result = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk()).andReturn();
    var document = json.readTree(result.getResponse().getContentAsString());
    assertThat(document.path("paths").has("/api/v1/bookings")).isTrue();
    assertThat(document.path("paths").has("/api/v1/slots")).isTrue();
    assertThat(document.path("paths").has("/api/v1/change-requests/{id}/decisions")).isTrue();
    assertThat(document.path("components").path("securitySchemes").has("bearerAuth")).isTrue();
  }
}
