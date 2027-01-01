package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.*;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.FileStorage;
import com.edudrive.administration.domain.port.StudentDocuments;
import com.edudrive.packages.application.service.PackageSettings.SchoolCalendar;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.UserAccounts;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.*;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Dossier élève et pièces justificatives (cahier §3.3.1). Accès : l'élève pour lui-même, le
 * secrétariat et l'admin pour tous. Consultation d'un dossier par le personnel et chaque
 * téléchargement de pièce sont tracés (cahier §4 : accès sensibles).
 */
@Service
@Transactional
public class DossierService {
  public static final long MAX_BYTES = 5L * 1024 * 1024;
  public static final int MAX_DOCUMENTS_PER_STUDENT = 30;
  private static final String MODULE = "DOSSIERS";

  /** Pièce prête à être envoyée ; l'appelant ferme le flux. */
  public record Download(StudentDocument document, InputStream content) {}

  private final StudentDocuments documents;
  private final FileIntake intake;
  private final FileStorage storage;
  private final UserAccounts users;
  private final SchoolSettingsService settings;
  private final AuditTrail audit;
  private final SchoolCalendar calendar;
  private final Clock clock;

  public DossierService(
      StudentDocuments documents, FileIntake intake, FileStorage storage, UserAccounts users,
      SchoolSettingsService settings, AuditTrail audit, SchoolCalendar calendar, Clock clock) {
    this.documents = documents;
    this.intake = intake;
    this.storage = storage;
    this.users = users;
    this.settings = settings;
    this.audit = audit;
    this.calendar = calendar;
    this.clock = clock;
  }

  /** Types acceptés : une photo d'identité est une image, pas un PDF. */
  static Set<FileType> allowedFor(DocumentType type) {
    return type == DocumentType.ID_PHOTO
        ? EnumSet.of(FileType.JPEG, FileType.PNG)
        : EnumSet.allOf(FileType.class);
  }

  // --- Lecture ---

  /** Dossier vu par le personnel : tracé. */
  public Dossier dossierForStaff(UUID actor, UUID studentId) {
    requireStudent(studentId);
    var dossier = build(studentId);
    trace(actor, "STUDENT_FILE_VIEWED", "STUDENT", studentId, Map.of(
        "documents", dossier.documents().size(), "complete", dossier.complete()));
    return dossier;
  }

  /** Dossier vu par l'élève lui-même : ses propres données, non tracé. */
  @Transactional(readOnly = true)
  public Dossier ownDossier(UUID student) {
    requireStudent(student);
    return build(student);
  }

  /** Téléchargement d'une pièce : toujours tracé, y compris par l'élève lui-même. */
  public Download download(UUID actor, UUID studentId, UUID documentId) {
    var doc = owned(studentId, documentId);
    InputStream content;
    try {
      content =
          storage
              .open(doc.file().storageKey())
              .orElseThrow(
                  () ->
                      new ApiException(
                          ApiException.Kind.NOT_FOUND, "FILE_UNAVAILABLE",
                          "Le fichier de cette pièce est introuvable dans le stockage."));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    trace(actor, "DOCUMENT_DOWNLOADED", "STUDENT_DOCUMENT", documentId, Map.of(
        "studentId", studentId.toString(), "type", doc.type().name(), "sha256", doc.file().sha256()));
    return new Download(doc, content);
  }

  // --- Écritures ---

  public StudentDocument upload(
      UUID actor, UUID studentId, DocumentType type, LocalDate expiresOn, InputStream content,
      String fileName) {
    requireStudent(studentId);
    users.findForUpdate(studentId); // compte des pièces sans course entre deux envois
    if (documents.countOfStudent(studentId) >= MAX_DOCUMENTS_PER_STUDENT)
      throw new ApiException(
          ApiException.Kind.CONFLICT, "TOO_MANY_DOCUMENTS",
          MAX_DOCUMENTS_PER_STUDENT + " pièces maximum par élève : supprimer les pièces inutiles.");
    var today = calendar.today();
    // Règles avant stockage : une pièce refusée n'écrit aucun fichier.
    rule(() -> StudentDocument.upload(studentId, type, expiresOn, null, actor, clock.instant(), today));
    StoredFile file = accept(content, fileName, type);
    // Le fichier déjà stocké est supprimé par FileIntake quand la transaction est annulée.
    if (documents.ofStudent(studentId).stream()
        .anyMatch(
            d ->
                d.type() == type
                    && d.status() != StudentDocument.Status.REJECTED
                    && d.displayStatus(today) != StudentDocument.Display.EXPIRED
                    && d.file().sha256().equals(file.sha256())))
      throw new ApiException(
          ApiException.Kind.CONFLICT, "DUPLICATE_DOCUMENT", "Ce fichier est déjà dans le dossier.");
    var doc = StudentDocument.upload(studentId, type, expiresOn, file, actor, clock.instant(), today);
    documents.create(doc);
    trace(actor, "DOCUMENT_UPLOADED", "STUDENT_DOCUMENT", doc.id(), Map.of(
        "studentId", studentId.toString(), "type", type.name(), "sizeBytes", file.sizeBytes(),
        "sha256", file.sha256()));
    return doc;
  }

  public StudentDocument review(
      UUID actor, UUID studentId, UUID documentId, boolean validate, String reason,
      LocalDate expiresOn, long expectedVersion) {
    var before = owned(studentId, documentId);
    var after =
        rule(
            () ->
                validate
                    ? before.validate(actor, expiresOn, clock.instant(), calendar.today())
                    : before.reject(actor, reason, clock.instant()));
    if (!documents.review(after, expectedVersion))
      throw new ApiException(
          ApiException.Kind.CONFLICT, "STALE_VERSION", "Pièce modifiée entre-temps : recharger.");
    var details = new LinkedHashMap<String, Object>();
    details.put("status", after.status().name());
    if (after.expiresOn() != null) details.put("expiresOn", after.expiresOn().toString());
    if (after.rejectionReason() != null) details.put("reason", after.rejectionReason());
    audit.record(new AuditEntry(
        actor, MODULE, validate ? "DOCUMENT_VALIDATED" : "DOCUMENT_REJECTED", "STUDENT_DOCUMENT",
        documentId.toString(), Map.of("status", before.status().name()), details));
    return documents.find(documentId).orElseThrow();
  }

  /** L'élève retire une pièce encore en attente (erreur d'envoi). Le fichier part après le commit. */
  public void deleteOwnPending(UUID student, UUID documentId) {
    var doc = owned(student, documentId);
    if (doc.status() != StudentDocument.Status.PENDING)
      throw new ApiException(
          ApiException.Kind.CONFLICT, "DOCUMENT_ALREADY_REVIEWED",
          "Une pièce relue ne peut plus être supprimée.");
    documents.delete(documentId);
    intake.discardAfterCommit(doc.file().storageKey());
    trace(student, "DOCUMENT_DELETED", "STUDENT_DOCUMENT", documentId, Map.of(
        "type", doc.type().name(), "sha256", doc.file().sha256()));
  }

  // --- Outils ---

  private Dossier build(UUID studentId) {
    return Dossier.of(
        studentId, documents.ofStudent(studentId), settings.current().requiredDocuments(),
        calendar.today());
  }

  public void requireStudent(UUID studentId) {
    users
        .findById(studentId)
        .filter(u -> u.role() == UserRole.STUDENT)
        .orElseThrow(() -> new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Élève introuvable."));
  }

  /** La pièce doit appartenir à l'élève de l'adresse : pas d'accès croisé par identifiant. */
  private StudentDocument owned(UUID studentId, UUID documentId) {
    return documents
        .find(documentId)
        .filter(d -> d.studentId().equals(studentId))
        .orElseThrow(() -> new ApiException(ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Pièce introuvable."));
  }

  private StoredFile accept(InputStream content, String fileName, DocumentType type) {
    try {
      return intake.accept(content, fileName, MAX_BYTES, allowedFor(type));
    } catch (FileRejectedException e) {
      throw new ApiException(ApiException.Kind.INVALID, e.getCode(), e.getMessage());
    }
  }

  private void trace(UUID actor, String action, String entityType, UUID id, Map<String, Object> values) {
    audit.record(new AuditEntry(actor, MODULE, action, entityType, id.toString(), null, values));
  }

  private static <T> T rule(Supplier<T> work) {
    try {
      return work.get();
    } catch (DocumentRuleException e) {
      throw new ApiException(
          e.getCode().equals("DOCUMENT_ALREADY_REVIEWED") ? ApiException.Kind.CONFLICT : ApiException.Kind.INVALID,
          e.getCode(), e.getMessage());
    }
  }
}
