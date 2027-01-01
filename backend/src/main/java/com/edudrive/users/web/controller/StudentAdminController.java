package com.edudrive.users.web.controller;

import com.edudrive.security.AuthenticatedUser;
import static com.edudrive.users.web.dto.UserDtos.*;

import com.edudrive.users.application.service.StudentAdminService.DeskStudent;
import com.edudrive.users.application.service.StudentAdminService.StudentChange;
import com.edudrive.users.application.service.StudentAdminService;
import com.edudrive.users.domain.model.StudentStatus;
import com.edudrive.users.domain.port.AccountDirectory.StudentSearch;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/** Secrétariat et administration : dossiers élèves (cahier §3.3.1). */
@RestController
@Validated
@RequestMapping("/api/v1/admin/students")
@Tag(name = "M1 - Élèves")
@SecurityRequirement(name = "bearerAuth")
public class StudentAdminController {
  private final StudentAdminService students;

  public StudentAdminController(StudentAdminService students) {
    this.students = students;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @Operation(summary = "Inscrire un élève au guichet : compte actif tout de suite")
  public StudentView create(
      @AuthenticationPrincipal AuthenticatedUser me, @Valid @RequestBody CreateStudentInput in) {
    return StudentView.of(
        students.create(
            me.id(),
            new DeskStudent(
                in.email(),
                in.phone(),
                in.firstName(),
                in.lastName(),
                in.licenseCategory(),
                in.initialPassword(),
                in.referentInstructorId())));
  }

  @GetMapping
  @Operation(summary = "Rechercher des élèves (nom, email, téléphone, statut, catégorie, référent)")
  public PageView<StudentView> search(
      @RequestParam(required = false) @Size(max = 100) String q,
      @RequestParam(required = false) StudentStatus status,
      @RequestParam(required = false) @Size(max = 30) String licenseCategory,
      @RequestParam(required = false) UUID referentInstructorId,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return PageView.of(
        students.search(
            new StudentSearch(q, status, licenseCategory, referentInstructorId, page, size)),
        StudentView::of);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Consulter un élève")
  public StudentView get(@PathVariable UUID id) {
    return StudentView.of(students.get(id));
  }

  @PutMapping("/{id}")
  @Operation(summary = "Modifier un élève (coordonnées, catégorie, statut du dossier)")
  public StudentView update(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateStudentInput in) {
    return StudentView.of(
        students.update(
            me.id(),
            id,
            new StudentChange(
                in.expectedVersion(),
                in.email(),
                in.phone(),
                in.firstName(),
                in.lastName(),
                in.licenseCategory(),
                in.studentStatus())));
  }

  @PutMapping("/{id}/referent")
  @Operation(summary = "Affecter ou retirer le moniteur référent")
  public StudentView referent(
      @AuthenticationPrincipal AuthenticatedUser me,
      @PathVariable UUID id,
      @RequestBody ReferentInput in) {
    return StudentView.of(students.setReferent(me.id(), id, in.instructorId()));
  }
}
