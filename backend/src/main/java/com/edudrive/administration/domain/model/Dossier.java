package com.edudrive.administration.domain.model;

import java.time.LocalDate;
import java.util.*;

/**
 * Dossier élève : ses pièces et, pour chaque type, l'état retenu. Complet quand chaque pièce
 * obligatoire a une version validée et non expirée.
 */
public record Dossier(UUID studentId, List<StudentDocument> documents, List<Item> checklist, boolean complete) {

  public enum ItemStatus {
    MISSING,
    PENDING,
    VALIDATED,
    REJECTED,
    EXPIRED
  }

  public record Item(DocumentType type, boolean required, ItemStatus status, UUID documentId) {}

  /** Meilleure pièce d'un type : validée > en attente > expirée > refusée ; la plus récente sinon. */
  private static final List<StudentDocument.Display> PRIORITY =
      List.of(
          StudentDocument.Display.VALIDATED, StudentDocument.Display.PENDING,
          StudentDocument.Display.EXPIRED, StudentDocument.Display.REJECTED);

  public static Dossier of(
      UUID studentId, List<StudentDocument> documents, Set<DocumentType> required, LocalDate today) {
    var sorted = new ArrayList<>(documents);
    sorted.sort(Comparator.comparing(StudentDocument::uploadedAt).reversed());
    var items = new ArrayList<Item>();
    for (var type : DocumentType.values()) {
      var best =
          sorted.stream()
              .filter(d -> d.type() == type)
              .min(Comparator.comparingInt(d -> PRIORITY.indexOf(d.displayStatus(today))));
      if (best.isEmpty() && !required.contains(type)) continue;
      items.add(
          new Item(
              type,
              required.contains(type),
              best.map(d -> ItemStatus.valueOf(d.displayStatus(today).name())).orElse(ItemStatus.MISSING),
              best.map(StudentDocument::id).orElse(null)));
    }
    boolean complete =
        items.stream().filter(Item::required).allMatch(i -> i.status() == ItemStatus.VALIDATED);
    return new Dossier(studentId, List.copyOf(sorted), List.copyOf(items), complete);
  }
}
