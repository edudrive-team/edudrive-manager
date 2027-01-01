package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.domain.model.Dossier;
import com.edudrive.administration.domain.model.Dossier.ItemStatus;
import com.edudrive.administration.domain.model.ReminderKind;
import com.edudrive.administration.domain.model.ReminderNeed;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.administration.domain.model.StudentDocument;
import com.edudrive.administration.domain.port.ReminderSource;
import com.edudrive.administration.domain.port.StudentDocuments;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** Pièces obligatoires manquantes, refusées, expirées ou bientôt expirées (§3.3.1). */
@Component
public class DossierReminderSource implements ReminderSource {
  private static final String SUBJECT = "DOSSIER";
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

  private final StudentDocuments documents;

  public DossierReminderSource(StudentDocuments documents) {
    this.documents = documents;
  }

  @Override
  public Set<ReminderKind> kinds() {
    return EnumSet.of(ReminderKind.DOCUMENTS_MISSING, ReminderKind.DOCUMENTS_EXPIRING);
  }

  @Override
  public List<ReminderNeed> needs(LocalDate today, SchoolSettings settings, Set<UUID> activeStudents) {
    if (settings.requiredDocuments().isEmpty()) return List.of();
    var byStudent =
        documents.ofStudents(activeStudents).stream()
            .collect(Collectors.groupingBy(StudentDocument::studentId));
    var needs = new ArrayList<ReminderNeed>();
    for (UUID student : activeStudents) {
      var dossier =
          Dossier.of(student, byStudent.getOrDefault(student, List.of()), settings.requiredDocuments(), today);
      missing(dossier, needs);
      expiring(dossier, today.plusDays(settings.expiringWithinDays()), needs);
    }
    return needs;
  }

  private static void missing(Dossier dossier, List<ReminderNeed> needs) {
    var labels = new ArrayList<String>();
    for (var item : dossier.checklist()) {
      if (!item.required()) continue;
      String label = item.type().label();
      switch (item.status()) {
        case MISSING -> labels.add(label);
        case REJECTED -> labels.add(label + " (refusé)");
        case EXPIRED -> labels.add(label + " (expiré)");
        default -> {} // en attente de relecture ou validé : rien à demander à l'élève
      }
    }
    if (!labels.isEmpty())
      needs.add(
          new ReminderNeed(
              dossier.studentId(), ReminderKind.DOCUMENTS_MISSING, SUBJECT, "Dossier incomplet",
              "Il manque à votre dossier : " + String.join(", ", labels)
                  + ". Ajoutez ces pièces dans l'application ou apportez-les au secrétariat."));
  }

  private static void expiring(Dossier dossier, LocalDate limit, List<ReminderNeed> needs) {
    var lines = new ArrayList<String>();
    for (var item : dossier.checklist()) {
      if (!item.required() || item.status() != ItemStatus.VALIDATED) continue;
      if (replacementPending(dossier, item.type())) continue;
      dossier.documents().stream()
          .filter(d -> d.id().equals(item.documentId()) && d.expiresOn() != null && !d.expiresOn().isAfter(limit))
          .forEach(d -> lines.add(item.type().label() + " (le " + DATE.format(d.expiresOn()) + ")"));
    }
    if (!lines.isEmpty())
      needs.add(
          new ReminderNeed(
              dossier.studentId(), ReminderKind.DOCUMENTS_EXPIRING, SUBJECT, "Pièce bientôt expirée",
              "Une pièce de votre dossier expire bientôt : " + String.join(", ", lines)
                  + ". Pensez à envoyer la nouvelle."));
  }

  private static boolean replacementPending(Dossier dossier, DocumentType type) {
    return dossier.documents().stream()
        .anyMatch(d -> d.type() == type && d.status() == StudentDocument.Status.PENDING);
  }
}
