package com.edudrive.administration.web.controller;

import com.edudrive.administration.application.service.AuditQueryService;
import com.edudrive.administration.domain.model.AuditQuery;
import com.edudrive.administration.web.dto.AuditDtos.AuditPageView;
import com.edudrive.administration.web.dto.AuditDtos.AuditView;
import com.edudrive.administration.web.dto.AuditDtos.FacetsView;
import com.edudrive.security.ApiException;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

/**
 * Journal d'audit (cahier §3.4.1), réservé à l'admin (SecurityConfig). Lecture seule : aucune
 * route POST, PUT, PATCH ni DELETE ; ces méthodes reçoivent 405.
 */
@RestController
@Validated
@RequestMapping("/api/v1/admin/audit-logs")
@Tag(name = "M1 - Journal d'audit")
@SecurityRequirement(name = "bearerAuth")
public class AuditLogController {
  private final AuditQueryService audit;
  private final ObjectMapper json;

  public AuditLogController(AuditQueryService audit, ObjectMapper json) {
    this.audit = audit;
    this.json = json;
  }

  @GetMapping
  @Operation(
      summary = "Rechercher dans le journal, du plus récent au plus ancien",
      description = "from inclus, to exclu (ISO 8601 avec décalage). Filtres facultatifs et cumulables.")
  public AuditPageView search(
      @RequestParam(required = false) OffsetDateTime from,
      @RequestParam(required = false) OffsetDateTime to,
      @RequestParam(required = false) UUID actorId,
      @RequestParam(required = false) @Size(max = 30) String module,
      @RequestParam(required = false) @Size(max = 50) String action,
      @RequestParam(required = false) @Size(max = 50) String entityType,
      @RequestParam(required = false) @Size(max = 50) String entityId,
      @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    if (from != null && to != null && !from.isBefore(to))
      throw new ApiException(
          ApiException.Kind.INVALID, "INVALID_PERIOD", "La date de fin doit suivre la date de début.", "to");
    var result =
        audit.search(
            new AuditQuery(
                from == null ? null : from.toInstant(),
                to == null ? null : to.toInstant(),
                actorId, module, action, entityType, entityId, page, size));
    return new AuditPageView(
        result.items().stream().map(r -> AuditView.of(r, json)).toList(),
        result.total(), result.page(), result.size());
  }

  @GetMapping("/facets")
  @Operation(summary = "Modules, actions et types présents, pour les listes de filtres")
  public FacetsView facets() {
    return FacetsView.of(audit.facets());
  }

  @GetMapping("/{id}")
  @Operation(summary = "Détail d'une trace")
  public AuditView get(@PathVariable UUID id) {
    return AuditView.of(audit.get(id), json);
  }
}
