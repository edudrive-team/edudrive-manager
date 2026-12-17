package com.edudrive.packages.infrastructure.persistence.entity;

import com.edudrive.packages.domain.model.LedgerEntry;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Registre en ajout seul : une ligne n'est jamais modifiée, une erreur se corrige par une autre. */
@Entity
@Immutable
@Table(name = "package_ledger_entries")
public class LedgerEntryEntity {
  @Id private UUID id;

  @Column(name = "student_package_id", nullable = false)
  private UUID studentPackageId;

  @Enumerated(EnumType.STRING)
  @Column(name = "entry_type", nullable = false, length = 20)
  private LedgerEntry.Type type;

  @Column(name = "minutes_delta", nullable = false)
  private int minutesDelta;

  @Column(name = "lesson_id")
  private UUID lessonId;

  @Column(name = "command_id", unique = true)
  private UUID commandId;

  @Column(length = 255)
  private String reason;

  @Column(name = "author_id")
  private UUID authorId;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "authorized_overdraft", nullable = false)
  private boolean authorizedOverdraft;

  protected LedgerEntryEntity() {}

  public LedgerEntryEntity(LedgerEntry e) {
    this.id = e.id();
    this.studentPackageId = e.studentPackageId();
    this.type = e.type();
    this.minutesDelta = e.minutesDelta();
    this.lessonId = e.lessonId();
    this.commandId = e.commandId();
    this.reason = e.reason();
    this.authorId = e.authorId();
    this.createdAt = e.createdAt();
    this.authorizedOverdraft = e.authorizedOverdraft();
  }

  public LedgerEntry toDomain() {
    return new LedgerEntry(
        id, studentPackageId, type, minutesDelta, lessonId, commandId, reason, authorId,
        createdAt, authorizedOverdraft);
  }
}
