package com.edudrive.users.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.security.ApiException;
import com.edudrive.users.application.service.ProfileService.ProfileChange;
import com.edudrive.users.domain.model.*;
import com.edudrive.users.domain.model.ContactIdentifier.Type;
import com.edudrive.users.domain.port.*;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.transaction.PlatformTransactionManager;

class ProfileServiceTests {
  private static final UUID ME = UUID.randomUUID();
  private static final Reauthentication.Proof PROOF = new Reauthentication.Proof("secret", null);

  private final UserAccounts users = mock(UserAccounts.class);
  private final StudentProfiles profiles = mock(StudentProfiles.class);
  private final AccountDirectory directory = mock(AccountDirectory.class);
  private final PendingContacts pending = mock(PendingContacts.class);
  private final AccountVerification verification = mock(AccountVerification.class);
  private final Reauthentication identity = mock(Reauthentication.class);
  private final ConfirmedLessons lessons = mock(ConfirmedLessons.class);
  private final AuditTrail trail = mock(AuditTrail.class);
  private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
  private final ProfileService service =
      new ProfileService(
          users,
          profiles,
          new ContactService(
              users, directory, pending, verification, new AccountAudit(trail), Clock.systemUTC(), transactions),
          identity,
          lessons,
          new AccountAudit(trail),
          mock(ProfilePhotos.class),
          transactions);

  @BeforeEach
  void prepare() {
    account(UserRole.STUDENT, "salma@profil.test");
    when(profiles.find(ME))
        .thenReturn(Optional.of(new StudentProfile(ME, "B", null, StudentStatus.ACTIVE)));
    when(pending.of(ME)).thenReturn(ContactState.NONE);
    when(profiles.isCategoryOffered("A")).thenReturn(true);
    when(directory.updateContact(eq(ME), eq(3L), any())).thenReturn(true);
  }

  private void account(UserRole role, String email) {
    when(users.findById(ME))
        .thenReturn(
            Optional.of(
                new UserAccount(
                    ME, email, "+212612345678", "x", "Salma", "Berrada", role, UserStatus.ACTIVE,
                    LoginGuard.CLEAR, 3)));
  }

  private static ProfileChange change(String phone, String category) {
    return new ProfileChange(3, "Salma", "Berrada", null, phone, category, PROOF);
  }

  private void assertRefused(ProfileChange change, ApiException.Kind kind, String code) {
    assertThatThrownBy(() -> service.update(ME, change))
        .isInstanceOfSatisfying(
            ApiException.class,
            e -> {
              assertThat(e.getKind()).isEqualTo(kind);
              assertThat(e.getCode()).isEqualTo(code);
            });
    verify(trail, never()).record(any());
    verify(transactions, never()).commit(any());
  }

  @Test
  void savesEverythingAndAuditsOldAndNewValues() {
    service.update(ME, new ProfileChange(3, " Salma ", "Alaoui", null, "06 98 76 54 32", "A", PROOF));
    verify(identity).require(any(), eq(PROOF));

    verify(directory)
        .updateContact(
            ME, 3, new ContactChange("Salma", "Alaoui", "salma@profil.test", "+212612345678"));
    verify(pending).request(eq(ME), eq(Type.PHONE), eq("+212698765432"), any());
    verify(verification).sendCode(any(), eq(Type.PHONE), eq("+212698765432"), eq(true));
    verify(profiles).save(ME, "A");
    var entry = ArgumentCaptor.forClass(AuditEntry.class);
    verify(trail, times(2)).record(entry.capture());
    assertThat(entry.getAllValues().get(0).action()).isEqualTo("CONTACT_CHANGE_REQUESTED");
    assertThat(entry.getValue().action()).isEqualTo("PROFILE_UPDATED");
    assertThat(entry.getValue().oldValues())
        .isEqualTo(Map.of("lastName", "Berrada", "licenseCategory", "B"));
    assertThat(entry.getValue().newValues())
        .isEqualTo(Map.of("lastName", "Alaoui", "licenseCategory", "A"));
  }

  @Test
  void absentFieldsStayUnchangedAndNothingIsAudited() {
    service.update(ME, change(null, null));

    verify(directory)
        .updateContact(
            ME, 3, new ContactChange("Salma", "Berrada", "salma@profil.test", "+212612345678"));
    verify(profiles, never()).save(any(), any());
    verify(trail, never()).record(any());
  }

  @Test
  void identityIsAskedOnlyToChangeOrRemoveAContact() {
    when(pending.of(ME)).thenReturn(new ContactState(null, "+212698765432", null, false));
    // Nom, catégorie, même numéro écrit autrement, ou numéro déjà en attente : rien de sensible.
    service.update(ME, change(null, "A"));
    service.update(ME, change("06 12 34 56 78", null));
    service.update(ME, change("0698765432", null));
    verifyNoInteractions(identity);
    service.update(ME, change("", null));
    verify(identity).require(any(), eq(PROOF));
  }

  @Test
  void refusedIdentityChangesNothingAndBadInputCostsNoAttempt() {
    assertRefused(change("12", null), ApiException.Kind.INVALID, "INVALID_PHONE");
    assertRefused(
        new ProfileChange(2, "Salma", "Berrada", null, "0698765432", null, PROOF),
        ApiException.Kind.CONFLICT,
        "STALE_VERSION");
    verifyNoInteractions(identity);
    doThrow(new ApiException(ApiException.Kind.INVALID, "INVALID_PASSWORD", "x")).when(identity).require(any(), any());
    assertRefused(change("0698765432", "A"), ApiException.Kind.INVALID, "INVALID_PASSWORD");
    verify(directory, never()).updateContact(any(), anyLong(), any());
  }

  @Test
  void staleVersionIsAConflict() {
    when(directory.updateContact(eq(ME), anyLong(), any())).thenReturn(false);
    assertRefused(change(null, "A"), ApiException.Kind.CONFLICT, "STALE_VERSION");
    verify(profiles, never()).save(any(), any());
  }

  @Test
  void categoryIsLockedOnceALessonWasConfirmed() {
    when(lessons.existFor(ME)).thenReturn(true);
    assertThat(service.get(ME).categoryLocked()).isTrue();
    assertRefused(change(null, "A"), ApiException.Kind.CONFLICT, "LICENSE_CATEGORY_LOCKED");
    verify(profiles, never()).save(any(), any());
  }

  @Test
  void lockedCategoryDoesNotPreventOtherChanges() {
    when(lessons.existFor(ME)).thenReturn(true);
    service.update(ME, change("0698765432", "B"));
    verify(trail).record(any());
  }

  @Test
  void categoryMustBeOffered() {
    assertRefused(change(null, "Z"), ApiException.Kind.INVALID, "UNKNOWN_CATEGORY");
  }

  @Test
  void onlyAStudentHasACategory() {
    account(UserRole.INSTRUCTOR, "karim@profil.test");
    when(profiles.find(ME)).thenReturn(Optional.empty());
    assertRefused(change(null, "A"), ApiException.Kind.INVALID, "NOT_A_STUDENT");
  }

  @Test
  void phoneIsValidated() {
    assertRefused(change("12", null), ApiException.Kind.INVALID, "INVALID_PHONE");
    assertRefused(change("a@b.ma", null), ApiException.Kind.INVALID, "INVALID_PHONE");
  }

  @Test
  void phoneCanBeRemovedOnlyWithAnEmail() {
    service.update(ME, change("", null));
    verify(directory)
        .updateContact(ME, 3, new ContactChange("Salma", "Berrada", "salma@profil.test", null));
    reset(trail, transactions);
    account(UserRole.STUDENT, null);
    assertRefused(change("", null), ApiException.Kind.INVALID, "CONTACT_REQUIRED");
  }

  @Test
  void phoneOfAnotherAccountIsAConflict() {
    when(directory.updateContact(eq(ME), eq(3L), any()))
        .thenThrow(new DataIntegrityViolationException("users_phone_key"));
    assertRefused(change("0698765432", null), ApiException.Kind.CONFLICT, "CONTACT_ALREADY_USED");
  }
}
