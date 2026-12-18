package com.edudrive.administration.web.dto;

import com.edudrive.administration.domain.model.DocumentType;
import com.edudrive.administration.domain.model.OpeningHours;
import com.edudrive.administration.domain.model.SchoolSettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.util.*;

/** Entrées et vues de la configuration de l'auto-école. */
public final class SettingsDtos {
  private SettingsDtos() {}

  public record RangeDto(@NotNull LocalTime opens, @NotNull LocalTime closes) {}

  public record SettingsInput(
      @NotBlank @Size(max = 150) String name,
      @Size(max = 255) String address,
      @Size(max = 30) String phone,
      @Size(max = 255) String email,
      @NotNull Map<DayOfWeek, @NotNull List<@NotNull @Valid RangeDto>> openingHours,
      @NotNull Set<@NotNull DocumentType> requiredDocuments,
      @NotNull @Min(0) @Max(6000) Integer lowBalanceMinutes,
      @NotNull @Min(0) @Max(365) Integer expiringWithinDays,
      @NotNull Long expectedVersion) {

    public Map<DayOfWeek, List<OpeningHours.TimeRange>> hours() {
      var days = new EnumMap<DayOfWeek, List<OpeningHours.TimeRange>>(DayOfWeek.class);
      openingHours.forEach(
          (day, ranges) ->
              days.put(day, ranges.stream().map(r -> new OpeningHours.TimeRange(r.opens(), r.closes())).toList()));
      return days;
    }
  }

  static Map<DayOfWeek, List<RangeDto>> hoursOf(OpeningHours hours) {
    var view = new EnumMap<DayOfWeek, List<RangeDto>>(DayOfWeek.class);
    for (var day : DayOfWeek.values())
      view.put(
          day,
          hours.days().getOrDefault(day, List.of()).stream()
              .map(r -> new RangeDto(r.opens(), r.closes()))
              .toList());
    return view;
  }

  public record DocumentTypeView(DocumentType code, String label, boolean canExpire, boolean required) {}

  public record SettingsView(
      String name,
      String address,
      String phone,
      String email,
      Map<DayOfWeek, List<RangeDto>> openingHours,
      List<DocumentTypeView> documentTypes,
      int lowBalanceMinutes,
      int expiringWithinDays,
      Instant updatedAt,
      UUID updatedBy,
      long version) {
    public static SettingsView of(SchoolSettings s) {
      return new SettingsView(
          s.name(), s.address(), s.phone(), s.email(), hoursOf(s.openingHours()),
          Arrays.stream(DocumentType.values())
              .map(t -> new DocumentTypeView(t, t.label(), t.canExpire(), s.requiredDocuments().contains(t)))
              .toList(),
          s.lowBalanceMinutes(), s.expiringWithinDays(), s.updatedAt(), s.updatedBy(), s.version());
    }
  }

  /** Informations publiques (écran de connexion, contact) : rien d'interne. */
  public record SchoolInfoView(
      String name, String address, String phone, String email, Map<DayOfWeek, List<RangeDto>> openingHours) {
    public static SchoolInfoView of(SchoolSettings s) {
      return new SchoolInfoView(s.name(), s.address(), s.phone(), s.email(), hoursOf(s.openingHours()));
    }
  }
}
