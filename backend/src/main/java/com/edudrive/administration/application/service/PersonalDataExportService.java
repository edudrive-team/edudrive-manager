package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.port.AuditLog;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.edudrive.administration.domain.port.PersonalDataContributor.PersonalFile;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Export des données personnelles (cahier §3.5.9) : M1 rassemble les contributions de chaque
 * domaine via le port PersonalDataContributor. Avec la seule partie M1, l'export fonctionne.
 */
@Service
public class PersonalDataExportService {
  public static final String ACTION = "PERSONAL_DATA_EXPORTED";
  private static final Logger log = LoggerFactory.getLogger(PersonalDataExportService.class);

  /** Fichier à placer dans l'archive : section (domaine) et nom déjà rendu sûr et unique. */
  public record ExportFile(String path, String storageKey) {}

  /** document : contenu de donnees.json ; files : fichiers à joindre (lus après la transaction). */
  public record Export(Map<String, Object> document, List<ExportFile> files) {}

  private final List<PersonalDataContributor> contributors;
  private final UserAccounts users;
  private final AuditLog auditLog;
  private final AuditTrail trail;
  private final Clock clock;
  private final Duration cooldown;

  public PersonalDataExportService(
      List<PersonalDataContributor> contributors,
      UserAccounts users,
      AuditLog auditLog,
      AuditTrail trail,
      Clock clock,
      @Value("${edudrive.privacy.export-cooldown:PT5M}") Duration cooldown) {
    this.contributors = sorted(contributors);
    this.users = users;
    this.auditLog = auditLog;
    this.trail = trail;
    this.clock = clock;
    this.cooldown = cooldown;
  }

  /** Domaines triés ; deux contributions avec le même nom empêchent le démarrage. */
  private static List<PersonalDataContributor> sorted(List<PersonalDataContributor> all) {
    var seen = new HashSet<String>();
    for (var c : all)
      if (!seen.add(c.domain()))
        throw new IllegalStateException("Deux PersonalDataContributor pour le domaine " + c.domain());
    return all.stream().sorted(Comparator.comparing(PersonalDataContributor::domain)).toList();
  }

  public List<String> domains() {
    return contributors.stream().map(PersonalDataContributor::domain).toList();
  }

  /**
   * Une demande par personne toutes les {@code cooldown} : le compte est verrouillé le temps du
   * contrôle, donc deux demandes simultanées ne passent pas toutes les deux.
   */
  @Transactional
  public Export prepare(UUID userId) {
    users.findForUpdate(userId).orElseThrow(() -> new ApiException(ApiException.Kind.NOT_FOUND, "USER_NOT_FOUND", "Compte introuvable."));
    Instant now = clock.instant();
    auditLog.lastOccurrence(ACTION, userId.toString())
        .map(last -> last.plus(cooldown))
        .filter(now::isBefore)
        .ifPresent(next -> {
          long minutes = Math.max(1, Duration.between(now, next).toSeconds() / 60 + 1);
          throw new ApiException(ApiException.Kind.TOO_MANY_REQUESTS, "EXPORT_TOO_FREQUENT",
              "Un export vient d'être fait : réessayez dans " + minutes + " min.");
        });

    var sections = new LinkedHashMap<String, Object>();
    var files = new ArrayList<ExportFile>();
    for (var c : contributors) {
      try {
        sections.put(c.domain(), c.export(userId));
        int i = 0;
        for (PersonalFile f : c.files(userId))
          files.add(new ExportFile(c.domain() + "/" + (++i) + "-" + safe(f.name()), f.storageKey()));
      } catch (RuntimeException e) {
        log.error("Contribution {} à l'export impossible pour {}", c.domain(), userId, e);
        throw new ApiException(ApiException.Kind.UNAVAILABLE, "EXPORT_UNAVAILABLE",
            "Export momentanément impossible (" + c.domain() + ") : réessayez plus tard.");
      }
    }

    var document = new LinkedHashMap<String, Object>();
    document.put("format", "edudrive-personal-data/1");
    document.put("userId", userId.toString());
    document.put("generatedAt", now.toString());
    document.put("domains", sections);
    document.put("files", files.stream().map(ExportFile::path).toList());

    trail.record(new AuditEntry(userId, "ADMINISTRATION", ACTION, "USER", userId.toString(), null,
        Map.of("domains", domains(), "files", files.size())));
    return new Export(document, files);
  }

  private static String safe(String name) {
    String cleaned = name == null ? "" : name.replaceAll("[^A-Za-z0-9._-]", "_");
    cleaned = cleaned.replaceAll("^\\.+", "");
    if (cleaned.isBlank()) cleaned = "fichier";
    return cleaned.length() > 100 ? cleaned.substring(cleaned.length() - 100) : cleaned;
  }
}
