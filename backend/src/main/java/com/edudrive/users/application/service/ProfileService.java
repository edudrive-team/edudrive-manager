package com.edudrive.users.application.service;

import static com.edudrive.users.application.service.AccountRules.*;

import com.edudrive.users.application.service.AccountAudit.Diff;
import com.edudrive.users.domain.model.StudentProfile;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.port.AccountDirectory;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.ProfilePhotos;
import com.edudrive.users.domain.port.UserAccounts;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Profil de l'utilisateur connecté. Il modifie son nom ; email, téléphone et catégorie passent par
 * le secrétariat, car ils servent à se connecter et conditionnent la formation.
 */
@Service
public class ProfileService {
  public record MyProfile(
      UserAccount account, Optional<StudentProfile> student, boolean hasPhoto) {}

  private final UserAccounts users;
  private final StudentProfiles profiles;
  private final AccountDirectory directory;
  private final AccountAudit audit;
  private final ProfilePhotos photos;

  public ProfileService(
      UserAccounts users,
      StudentProfiles profiles,
      AccountDirectory directory,
      AccountAudit audit,
      ProfilePhotos photos) {
    this.users = users;
    this.profiles = profiles;
    this.directory = directory;
    this.audit = audit;
    this.photos = photos;
  }

  @Transactional(readOnly = true)
  public MyProfile get(UUID me) {
    var account = users.findById(me).orElseThrow(() -> notFound("Compte"));
    return new MyProfile(account, profiles.find(me), photos.find(me).isPresent());
  }

  @Transactional
  public MyProfile rename(UUID me, long expectedVersion, String firstName, String lastName) {
    var before = get(me).account();
    var change =
        contact(firstName, lastName, before.email(), before.phone());
    if (!directory.updateContact(me, expectedVersion, change)) throw stale();
    var diff =
        new Diff()
            .field("firstName", before.firstName(), change.firstName())
            .field("lastName", before.lastName(), change.lastName());
    if (!diff.isEmpty()) audit.record(me, "PROFILE_UPDATED", me, diff);
    return get(me);
  }
}
