package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.domain.model.MeetingPoint;
import com.edudrive.administration.domain.model.OpeningHours;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.administration.domain.model.SettingsRuleException;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.SchoolSettingsStore;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.ContactIdentifier;
import java.time.Clock;
import java.time.DayOfWeek;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Configuration de l'auto-école (cahier §3.4.2) : lecture par le personnel, modification par l'admin. */
@Service
@Transactional
public class SchoolSettingsService {
  /** meetingPoints et reminderDays null : inchangés (application mobile d'une version précédente). */
  public record Draft(
      String name,
      String address,
      String phone,
      String email,
      Map<DayOfWeek, List<OpeningHours.TimeRange>> openingHours,
      Set<DocumentType> requiredDocuments,
      int lowBalanceMinutes,
      int expiringWithinDays,
      List<MeetingPoint> meetingPoints,
      List<Integer> reminderDays) {}

  private final SchoolSettingsStore store;
  private final AuditTrail audit;
  private final Clock clock;

  public SchoolSettingsService(SchoolSettingsStore store, AuditTrail audit, Clock clock) {
    this.store = store;
    this.audit = audit;
    this.clock = clock;
  }

  @Transactional(readOnly = true)
  public SchoolSettings current() {
    return store.get();
  }

  public SchoolSettings update(UUID actor, Draft d, long expectedVersion) {
    var before = store.get();
    var after = build(actor, d, before);
    var changed = diff(describe(before), describe(after));
    if (changed.before().isEmpty()) {
      if (before.version() != expectedVersion) throw stale();
      return before; // rien à changer : pas de nouvelle version ni de trace
    }
    if (!store.save(after, expectedVersion)) throw stale();
    audit.record(
        new AuditEntry(
            actor, "ADMINISTRATION", "SETTINGS_UPDATED", "SCHOOL_SETTINGS", "1",
            changed.before(), changed.after()));
    return store.get();
  }

  private SchoolSettings build(UUID actor, Draft d, SchoolSettings before) {
    try {
      return new SchoolSettings(
          d.name().trim(),
          blankToNull(d.address()),
          phone(d.phone()),
          email(d.email()),
          new OpeningHours(d.openingHours()),
          d.requiredDocuments(),
          d.lowBalanceMinutes(),
          d.expiringWithinDays(),
          d.meetingPoints() == null ? before.meetingPoints() : d.meetingPoints(),
          d.reminderDays() == null ? before.reminderDays() : d.reminderDays(),
          clock.instant(),
          actor,
          before.version());
    } catch (SettingsRuleException e) {
      throw new ApiException(ApiException.Kind.INVALID, e.getCode(), e.getMessage());
    }
  }

  private static String phone(String raw) {
    if (blankToNull(raw) == null) return null;
    return ContactIdentifier.parse(raw)
        .filter(c -> c.type() == ContactIdentifier.Type.PHONE)
        .map(ContactIdentifier::value)
        .orElseThrow(() -> new ApiException(ApiException.Kind.INVALID, "INVALID_PHONE", "Téléphone invalide : 05, 06 ou 07 suivi de 8 chiffres, ou +212 suivi de 9 chiffres.", "phone"));
  }

  private static String email(String raw) {
    if (blankToNull(raw) == null) return null;
    return ContactIdentifier.parse(raw)
        .filter(c -> c.type() == ContactIdentifier.Type.EMAIL)
        .map(ContactIdentifier::value)
        .orElseThrow(() -> new ApiException(ApiException.Kind.INVALID, "INVALID_EMAIL", "Email invalide.", "email"));
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }

  private static ApiException stale() {
    return new ApiException(
        ApiException.Kind.CONFLICT, "STALE_VERSION",
        "La configuration a été modifiée entre-temps : recharger avant d'enregistrer.");
  }

  /** Valeurs comparables pour l'audit (avant/après des seuls champs modifiés). */
  private static Map<String, Object> describe(SchoolSettings s) {
    var m = new LinkedHashMap<String, Object>();
    m.put("name", s.name());
    m.put("address", s.address());
    m.put("phone", s.phone());
    m.put("email", s.email());
    var hours = new LinkedHashMap<String, Object>();
    s.openingHours().days().forEach(
        (day, ranges) ->
            hours.put(day.name(), ranges.stream().map(r -> r.opens() + "-" + r.closes()).toList()));
    m.put("openingHours", hours);
    m.put("requiredDocuments", s.requiredDocuments().stream().map(Enum::name).sorted().toList());
    m.put("lowBalanceMinutes", s.lowBalanceMinutes());
    m.put("expiringWithinDays", s.expiringWithinDays());
    m.put("meetingPoints", s.meetingPoints().stream().map(SchoolSettingsService::describe).toList());
    m.put("reminderDays", s.reminderDays());
    return m;
  }

  private static Map<String, Object> describe(MeetingPoint p) {
    var m = new LinkedHashMap<String, Object>();
    m.put("name", p.name());
    m.put("address", p.address());
    m.put("latitude", p.latitude());
    m.put("longitude", p.longitude());
    return m;
  }

  private record Diff(Map<String, Object> before, Map<String, Object> after) {}

  private static Diff diff(Map<String, Object> before, Map<String, Object> after) {
    var b = new LinkedHashMap<String, Object>();
    var a = new LinkedHashMap<String, Object>();
    before.forEach(
        (k, v) -> {
          if (!Objects.equals(v, after.get(k))) {
            b.put(k, v);
            a.put(k, after.get(k));
          }
        });
    return new Diff(b, a);
  }
}
