package com.edudrive.administration.infrastructure.persistence.entity;

import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.domain.model.FileType;
import com.edudrive.administration.domain.model.StoredFile;
import com.edudrive.administration.domain.model.StudentDocument;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "student_documents")
public class StudentDocumentEntity {
  @Id private UUID id;

  @Column(name = "student_id", nullable = false, updatable = false)
  private UUID studentId;

  @Enumerated(EnumType.STRING)
  @Column(name = "document_type", nullable = false, updatable = false, length = 30)
  private DocumentType type;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StudentDocument.Status status;

  @Column(name = "expires_on")
  private LocalDate expiresOn;

  @Column(name = "storage_key", nullable = false, updatable = false, length = 64)
  private String storageKey;

  @Column(name = "original_name", nullable = false, updatable = false, length = 255)
  private String originalName;

  @Column(name = "content_type", nullable = false, updatable = false, length = 50)
  private String contentType;

  @Column(name = "size_bytes", nullable = false, updatable = false)
  private long sizeBytes;

  /** char(64) en base : une empreinte SHA-256 en hexadécimal a toujours 64 caractères. */
  @JdbcTypeCode(SqlTypes.CHAR)
  @Column(nullable = false, updatable = false, length = 64)
  private String sha256;

  @Column(name = "uploaded_by", updatable = false)
  private UUID uploadedBy;

  @Column(name = "uploaded_at", nullable = false, updatable = false)
  private Instant uploadedAt;

  @Column(name = "reviewed_by")
  private UUID reviewedBy;

  @Column(name = "reviewed_at")
  private Instant reviewedAt;

  @Column(name = "rejection_reason", length = 255)
  private String rejectionReason;

  @Version private long version;

  protected StudentDocumentEntity() {}

  public StudentDocumentEntity(StudentDocument d) {
    this.id = d.id();
    this.studentId = d.studentId();
    this.type = d.type();
    this.storageKey = d.file().storageKey();
    this.originalName = d.file().originalName();
    this.contentType = d.file().type().mediaType();
    this.sizeBytes = d.file().sizeBytes();
    this.sha256 = d.file().sha256();
    this.uploadedBy = d.uploadedBy();
    this.uploadedAt = d.uploadedAt();
    review(d);
  }

  public void review(StudentDocument d) {
    this.status = d.status();
    this.expiresOn = d.expiresOn();
    this.reviewedBy = d.reviewedBy();
    this.reviewedAt = d.reviewedAt();
    this.rejectionReason = d.rejectionReason();
  }

  public long getVersion() {
    return version;
  }

  public StudentDocument toDomain() {
    var fileType =
        Arrays.stream(FileType.values()).filter(t -> t.mediaType().equals(contentType)).findFirst().orElseThrow();
    return new StudentDocument(
        id, studentId, type, status, expiresOn,
        new StoredFile(storageKey, fileType, sizeBytes, sha256, originalName),
        uploadedBy, uploadedAt, reviewedBy, reviewedAt, rejectionReason, version);
  }
}
