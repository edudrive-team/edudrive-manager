package com.edudrive.fleet.web.controller;

import com.edudrive.fleet.application.service.FleetService;
import com.edudrive.security.AuthenticatedUser;
import com.edudrive.common.web.M4Access;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.edudrive.fleet.domain.model.ReadingSource;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleIncidentEntity;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleReadingEntity;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import com.edudrive.fleet.web.dto.*;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Expose les opérations HTTP de flotte, les relevés et les incidents. */
@RestController
@RequestMapping("/api/fleet")
public class FleetController {
    private final FleetService fleet;
    public FleetController(FleetService fleet){this.fleet=fleet;}

    /** Catalogue réduit, accessible aux utilisateurs authentifiés. */
    @GetMapping("/catalog")
    public List<VehicleCatalogItem> catalog(@AuthenticationPrincipal AuthenticatedUser me,
            @RequestParam(name="onDate", required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate date) {
        M4Access.require(me);
        return fleet.catalog(date == null ? LocalDate.now() : date).stream().map(VehicleCatalogItem::from).toList();
    }

    /** Liste les véhicules de la flotte. */
    /** Retourne la fiche du véhicule demandé. */
    /** Crée une fiche véhicule. */
    @GetMapping("/vehicles") public List<VehicleResponse> list(){return fleet.list().stream().map(VehicleResponse::from).toList();}
    @GetMapping("/vehicles/{id}") public VehicleResponse get(@PathVariable("id") UUID id){return VehicleResponse.from(fleet.get(id));}
    @PostMapping("/vehicles") @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse register(@Valid @RequestBody VehicleRequest request){return VehicleResponse.from(fleet.register(request));}
    /** Demande un changement d'état du véhicule. */
    @PatchMapping("/vehicles/{id}/status") public VehicleResponse status(@PathVariable("id") UUID id,@Valid @RequestBody StatusRequest request){return VehicleResponse.from(fleet.changeStatus(id,request.status()));}

    /** Ajoute un relevé de kilométrage et de carburant. */
    @PostMapping("/vehicles/{id}/readings") @ResponseStatus(HttpStatus.CREATED)
    public ReadingResponse reading(@PathVariable("id") UUID id,@Valid @RequestBody ReadingRequest request){
        return ReadingResponse.from(fleet.recordReading(id,request.recordedAt(),request.odometerKm(),request.fuelLiters(),request.source(),request.note()));
    }
    /** Retourne les derniers relevés du véhicule. */
    @GetMapping("/vehicles/{id}/readings") public List<ReadingResponse> readings(@PathVariable("id") UUID id){return fleet.readings(id).stream().map(ReadingResponse::from).toList();}

    /** Déclare un incident et transmet la clé de commande. */
    @PostMapping("/vehicles/{id}/incidents") @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse report(@PathVariable("id") UUID id,@Valid @RequestBody IncidentRequest request,
                                        @RequestHeader("Idempotency-Key") String idempotencyKey, @AuthenticationPrincipal AuthenticatedUser me){
        return IncidentResponse.from(fleet.reportIncident(id,request.description(),M4Access.require(me).id(),request.lessonReference(),idempotencyKey,request.severity()));
    }
    /** Marque l'incident comme pris en charge. */
    @PostMapping("/vehicles/{vehicleId}/incidents/{incidentId}/claim")
    public IncidentResponse claim(@PathVariable("vehicleId") UUID vehicleId,@PathVariable("incidentId") UUID incidentId){
        return IncidentResponse.from(fleet.claimIncident(vehicleId,incidentId));
    }
    /** Résout l'incident et demande le recalcul de l'état du véhicule. */
    @PostMapping("/vehicles/{vehicleId}/incidents/{incidentId}/resolve")
    public IncidentResponse resolve(@PathVariable("vehicleId") UUID vehicleId,@PathVariable("incidentId") UUID incidentId){return IncidentResponse.from(fleet.resolveIncident(vehicleId,incidentId));}
    /** Liste les incidents du véhicule. */
    @GetMapping("/vehicles/{id}/incidents") public List<IncidentResponse> incidents(@PathVariable("id") UUID id){return fleet.incidents(id).stream().map(IncidentResponse::from).toList();}

    /** Public module contract consumed by M2; it checks mechanical/document state, never time-slot occupancy. */
    /** Retourne l'aptitude du véhicule à la date demandée. */
    @GetMapping("/vehicles/{id}/eligibility")
    public EligibilityResponse eligibility(@PathVariable("id") UUID id,@RequestParam(name="onDate",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate onDate){
        List<String> reasons=fleet.eligibility(id,onDate==null?LocalDate.now():onDate);
        return new EligibilityResponse(id,reasons.isEmpty(),reasons);
    }
}
