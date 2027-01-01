package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.domain.model.MeetingPoint;
import com.edudrive.administration.domain.model.OpeningHours;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.administration.domain.port.SchoolSettingsStore;
import com.edudrive.administration.infrastructure.persistence.entity.SchoolSettingsEntity;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional
public class JpaSchoolSettingsStore implements SchoolSettingsStore {
  private final EntityManager entities;

  public JpaSchoolSettingsStore(EntityManager entities) {
    this.entities = entities;
  }

  @Override
  @Transactional(readOnly = true)
  public SchoolSettings get() {
    return toDomain(entities.find(SchoolSettingsEntity.class, SchoolSettingsEntity.SINGLE_ROW));
  }

  @Override
  public boolean save(SchoolSettings s, long expectedVersion) {
    // Verrou de la ligne : deux admins ne peuvent pas valider la même version.
    var e =
        entities.find(
            SchoolSettingsEntity.class, SchoolSettingsEntity.SINGLE_ROW, LockModeType.PESSIMISTIC_WRITE);
    if (e.getVersion() != expectedVersion) return false;
    e.set(
        s.name(), s.address(), s.phone(), s.email(), hoursToJson(s.openingHours()),
        s.requiredDocuments().stream().map(Enum::name).sorted().toList(),
        s.lowBalanceMinutes(), s.expiringWithinDays(),
        s.meetingPoints().stream().map(JpaSchoolSettingsStore::pointToJson).toList(), s.reminderDays(),
        s.updatedAt(), s.updatedBy());
    entities.flush();
    return true;
  }

  private static Map<String, List<Map<String, String>>> hoursToJson(OpeningHours hours) {
    var json = new LinkedHashMap<String, List<Map<String, String>>>();
    hours.days().forEach(
        (day, ranges) ->
            json.put(
                day.name(),
                ranges.stream()
                    .map(r -> Map.of("opens", r.opens().toString(), "closes", r.closes().toString()))
                    .toList()));
    return json;
  }

  private static Map<String, Object> pointToJson(MeetingPoint p) {
    var json = new LinkedHashMap<String, Object>();
    json.put("id", p.id().toString());
    json.put("name", p.name());
    json.put("address", p.address());
    json.put("latitude", p.latitude());
    json.put("longitude", p.longitude());
    return json;
  }

  private static MeetingPoint pointFromJson(Map<String, Object> json) {
    return new MeetingPoint(
        UUID.fromString((String) json.get("id")), (String) json.get("name"), (String) json.get("address"),
        ((Number) json.get("latitude")).doubleValue(), ((Number) json.get("longitude")).doubleValue());
  }

  private static SchoolSettings toDomain(SchoolSettingsEntity e) {
    var days = new EnumMap<DayOfWeek, List<OpeningHours.TimeRange>>(DayOfWeek.class);
    e.getOpeningHours()
        .forEach(
            (day, ranges) ->
                days.put(
                    DayOfWeek.valueOf(day),
                    ranges.stream()
                        .map(
                            r ->
                                new OpeningHours.TimeRange(
                                    LocalTime.parse(r.get("opens")), LocalTime.parse(r.get("closes"))))
                        .toList()));
    var documents = EnumSet.noneOf(DocumentType.class);
    e.getRequiredDocuments().forEach(d -> documents.add(DocumentType.valueOf(d)));
    return new SchoolSettings(
        e.getName(), e.getAddress(), e.getPhone(), e.getEmail(), new OpeningHours(days), documents,
        e.getLowBalanceMinutes(), e.getExpiringWithinDays(),
        e.getMeetingPoints().stream().map(JpaSchoolSettingsStore::pointFromJson).toList(),
        e.getReminderDays(), e.getUpdatedAt(), e.getUpdatedBy(),
        e.getVersion());
  }
}
