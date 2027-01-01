package com.edudrive.users.web.dto;

import com.edudrive.users.domain.model.*;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.SortedSet;
import java.util.UUID;

/** Entrées et vues des écrans de gestion ; jamais de mot de passe ni de hachage en sortie. */
public final class UserDtos {
  private UserDtos() {}

  public record CreateStudentInput(
      @Size(max = 255) String email,
      @Size(max = 30) String phone,
      @NotBlank @Size(max = 100) String firstName,
      @NotBlank @Size(max = 100) String lastName,
      @NotBlank @Size(max = 30) String licenseCategory,
      UUID referentInstructorId) {}

  public record UpdateStudentInput(
      @NotNull @PositiveOrZero Long expectedVersion,
      @Size(max = 255) String email,
      @Size(max = 30) String phone,
      @NotBlank @Size(max = 100) String firstName,
      @NotBlank @Size(max = 100) String lastName,
      @NotBlank @Size(max = 30) String licenseCategory,
      @NotNull StudentStatus studentStatus) {}

  /** instructorId null : retirer le référent. */
  public record ReferentInput(UUID instructorId) {}

  public record CreateStaffInput(
      @NotNull UserRole role,
      @Size(max = 255) String email,
      @Size(max = 30) String phone,
      @NotBlank @Size(max = 100) String firstName,
      @NotBlank @Size(max = 100) String lastName,
      Set<@NotBlank @Size(max = 30) String> categories) {}

  public record UpdateStaffInput(
      @NotNull @PositiveOrZero Long expectedVersion,
      @Size(max = 255) String email,
      @Size(max = 30) String phone,
      @NotBlank @Size(max = 100) String firstName,
      @NotBlank @Size(max = 100) String lastName) {}

  public record CategoriesInput(
      @NotNull @PositiveOrZero Long expectedVersion,
      @NotNull Set<@NotBlank @Size(max = 30) String> categories) {}

  public record StatusInput(@NotNull UserStatus status) {}

  /** Code reçu sur le nouveau contact. */
  public record ContactCodeInput(@NotNull @Pattern(regexp = "\\d{6}") String code) {}

  /** email, phone et licenseCategory absents : inchangés ; email ou phone vide : retiré. */
  public record UpdateMeInput(
      @NotNull @PositiveOrZero Long expectedVersion,
      @NotBlank @Size(max = 100) String firstName,
      @NotBlank @Size(max = 100) String lastName,
      @Size(max = 255) String email,
      @Size(max = 30) String phone,
      @Size(min = 1, max = 30) String licenseCategory,
      @Size(max = 200) String currentPassword,
      @Size(max = 10_000) String googleIdToken) {
    /** Aucun secret dans un journal. */
    @Override
    public String toString() {
      return "UpdateMeInput[expectedVersion=" + expectedVersion + "]";
    }
  }

  /** pendingEmail, pendingPhone : à confirmer, sans effet d'ici là. invitedAt : dernière invitation. */
  public record StudentView(
      UUID id,
      String firstName,
      String lastName,
      String email,
      String phone,
      UserStatus accountStatus,
      String licenseCategory,
      StudentStatus studentStatus,
      UUID referentInstructorId,
      String pendingEmail,
      String pendingPhone,
      Instant invitedAt,
      long version) {
    public static StudentView of(StudentRecord r) {
      var a = r.account();
      var p = r.profile();
      return new StudentView(
          a.id(), a.firstName(), a.lastName(), a.email(), a.phone(), a.status(),
          p.licenseCategory(), p.status(), p.referentInstructorId(), r.contacts().pendingEmail(),
          r.contacts().pendingPhone(), r.contacts().invitedAt(), a.version());
    }
  }

  /** Moniteur vu par un élève : jamais d'email ni de téléphone. */
  public record InstructorView(
      UUID id, String firstName, String lastName, SortedSet<String> categories) {
    public static InstructorView of(StaffRecord r) {
      var a = r.account();
      return new InstructorView(a.id(), a.firstName(), a.lastName(), r.categories());
    }
  }

  public record StaffView(
      UUID id,
      UserRole role,
      String firstName,
      String lastName,
      String email,
      String phone,
      UserStatus accountStatus,
      SortedSet<String> categories,
      String pendingEmail,
      String pendingPhone,
      Instant invitedAt,
      long version) {
    public static StaffView of(StaffRecord r) {
      var a = r.account();
      return new StaffView(
          a.id(), a.role(), a.firstName(), a.lastName(), a.email(), a.phone(), a.status(),
          r.categories(), r.contacts().pendingEmail(), r.contacts().pendingPhone(),
          r.contacts().invitedAt(), a.version());
    }
  }

  /** Profil de l'utilisateur connecté ; student est null pour le personnel. */
  public record MeView(
      UUID id,
      UserRole role,
      String firstName,
      String lastName,
      String email,
      String phone,
      String pendingEmail,
      String pendingPhone,
      boolean hasPassword,
      long version,
      StudentPart student,
      String photoPath) {
    /** licenseCategoryLocked : une leçon a été confirmée, l'élève ne change plus de catégorie. */
    public record StudentPart(
        String licenseCategory,
        StudentStatus status,
        UUID referentInstructorId,
        boolean licenseCategoryLocked) {}
  }

  public record PageView<T>(List<T> items, long total, int page, int size) {
    public static <S, T> PageView<T> of(
        PageResult<S> page, java.util.function.Function<S, T> mapper) {
      var mapped = page.map(mapper);
      return new PageView<>(mapped.items(), mapped.total(), mapped.page(), mapped.size());
    }
  }
}
