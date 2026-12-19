package com.edudrive.users.application.service;

import com.edudrive.administration.application.service.FileIntake;
import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.model.FileRejectedException;
import com.edudrive.administration.domain.model.FileType;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.FileStorage;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.ProfilePhoto;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.ProfilePhotos;
import com.edudrive.users.domain.port.StudentProfiles;
import com.edudrive.users.domain.port.UserAccounts;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.EnumSet;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Photo de profil. Chacun gère la sienne ; la voient : l'intéressé, le secrétariat, l'admin et,
 * pour un élève, son moniteur référent (qui ne voit rien d'autre du dossier).
 */
@Service
@Transactional
public class ProfilePhotoService {
  public static final long MAX_BYTES = 2L * 1024 * 1024;

  public record Photo(ProfilePhoto meta, InputStream content) {}

  private final ProfilePhotos photos;
  private final FileIntake intake;
  private final FileStorage storage;
  private final UserAccounts users;
  private final StudentProfiles students;
  private final AuditTrail audit;
  private final Clock clock;

  public ProfilePhotoService(
      ProfilePhotos photos, FileIntake intake, FileStorage storage, UserAccounts users,
      StudentProfiles students, AuditTrail audit, Clock clock) {
    this.photos = photos;
    this.intake = intake;
    this.storage = storage;
    this.users = users;
    this.students = students;
    this.audit = audit;
    this.clock = clock;
  }

  public ProfilePhoto replace(UUID me, InputStream content, String fileName) {
    users.findForUpdate(me); // deux envois simultanés : l'un après l'autre
    var file = accept(content, fileName);
    var photo = new ProfilePhoto(file.storageKey(), file.type().mediaType(), clock.instant());
    photos.replace(me, photo).ifPresent(old -> intake.discardAfterCommit(old.storageKey()));
    audit.record(new AuditEntry(me, "USERS", "PHOTO_UPDATED", "USER", me.toString(), null,
        Map.of("sizeBytes", file.sizeBytes(), "sha256", file.sha256())));
    return photo;
  }

  public void remove(UUID me) {
    photos.remove(me).ifPresent(old -> {
      intake.discardAfterCommit(old.storageKey());
      audit.record(new AuditEntry(me, "USERS", "PHOTO_REMOVED", "USER", me.toString(), null, null));
    });
  }

  @Transactional(readOnly = true)
  public Photo open(UUID viewer, UUID owner) {
    var viewerAccount = users.findById(viewer).orElseThrow(ProfilePhotoService::notFound);
    if (!canSee(viewerAccount, owner)) throw notFound(); // pas d'indice sur l'existence d'une photo
    var meta = photos.find(owner).orElseThrow(ProfilePhotoService::notFound);
    try {
      return new Photo(meta, storage.open(meta.storageKey()).orElseThrow(ProfilePhotoService::notFound));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private boolean canSee(UserAccount viewer, UUID owner) {
    if (viewer.id().equals(owner)) return true;
    if (viewer.role() == UserRole.ADMIN || viewer.role() == UserRole.SECRETARY) return true;
    return viewer.role() == UserRole.INSTRUCTOR
        && students.find(owner).map(s -> viewer.id().equals(s.referentInstructorId())).orElse(false);
  }

  private com.edudrive.administration.domain.model.StoredFile accept(InputStream content, String fileName) {
    try {
      return intake.accept(content, fileName, MAX_BYTES, EnumSet.of(FileType.JPEG, FileType.PNG));
    } catch (FileRejectedException e) {
      throw new ApiException(ApiException.Kind.INVALID, e.getCode(), e.getMessage());
    }
  }

  private static ApiException notFound() {
    return new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Photo introuvable.");
  }
}
