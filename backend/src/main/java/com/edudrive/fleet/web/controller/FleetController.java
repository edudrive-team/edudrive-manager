package com.edudrive.fleet.web.controller;

import com.edudrive.fleet.application.service.FleetService;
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

/**
 * REST adapter for the fleet module. It translates HTTP input into application calls and serializes responses.
 */
@RestController
@RequestMapping("/api/fleet")
public class FleetController {
    private final FleetService fleet;
    public FleetController(FleetService fleet){this.fleet=fleet;}

    /** HTTP GET endpoint for /vehicles. */
    @GetMapping("/vehicles") public List<VehicleResponse> list(){return fleet.list().stream().map(VehicleResponse::from).toList();}
    /** HTTP GET endpoint for /vehicles/{id}. */
    @GetMapping("/vehicles/{id}") public VehicleResponse get(@PathVariable("id") UUID id){return VehicleResponse.from(fleet.get(id));}
    /** HTTP POST endpoint for /vehicles. */
    @PostMapping("/vehicles") @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse register(@Valid @RequestBody VehicleRequest request){return VehicleResponse.from(fleet.register(request));}
    /** HTTP PATCH endpoint for /vehicles/{id}/status. */
    @PatchMapping("/vehicles/{id}/status") public VehicleResponse status(@PathVariable("id") UUID id,@Valid @RequestBody StatusRequest request){return VehicleResponse.from(fleet.changeStatus(id,request.status()));}

    /** HTTP POST endpoint for /vehicles/{id}/readings. */
    @PostMapping("/vehicles/{id}/readings") @ResponseStatus(HttpStatus.CREATED)
    public ReadingResponse reading(@PathVariable("id") UUID id,@Valid @RequestBody ReadingRequest request){
        return ReadingResponse.from(fleet.recordReading(id,request.recordedAt(),request.odometerKm(),request.fuelLiters(),request.source(),request.note()));
    }
    /** HTTP GET endpoint for /vehicles/{id}/readings. */
    @GetMapping("/vehicles/{id}/readings") public List<ReadingResponse> readings(@PathVariable("id") UUID id){return fleet.readings(id).stream().map(ReadingResponse::from).toList();}

    /** HTTP POST endpoint for /vehicles/{id}/incidents. */
    @PostMapping("/vehicles/{id}/incidents") @ResponseStatus(HttpStatus.CREATED)
    public IncidentResponse report(@PathVariable("id") UUID id,@Valid @RequestBody IncidentRequest request,
                                        @RequestHeader("Idempotency-Key") String idempotencyKey){
        return IncidentResponse.from(fleet.reportIncident(id,request.description(),null,request.lessonReference(),idempotencyKey));
    }
    /** HTTP POST endpoint for /vehicles/{vehicleId}/incidents/{incidentId}/resolve. */
    @PostMapping("/vehicles/{vehicleId}/incidents/{incidentId}/resolve")
    public IncidentResponse resolve(@PathVariable("vehicleId") UUID vehicleId,@PathVariable("incidentId") UUID incidentId){return IncidentResponse.from(fleet.resolveIncident(vehicleId,incidentId));}
    /** HTTP GET endpoint for /vehicles/{id}/incidents. */
    @GetMapping("/vehicles/{id}/incidents") public List<IncidentResponse> incidents(@PathVariable("id") UUID id){return fleet.incidents(id).stream().map(IncidentResponse::from).toList();}

    /** Public module contract consumed by M2; it checks mechanical/document state, never time-slot occupancy. */
    /** HTTP GET endpoint for /vehicles/{id}/eligibility. */
    @GetMapping("/vehicles/{id}/eligibility")
    public EligibilityResponse eligibility(@PathVariable("id") UUID id,@RequestParam(name="onDate",required=false) @DateTimeFormat(iso=DateTimeFormat.ISO.DATE) LocalDate onDate){
        List<String> reasons=fleet.eligibility(id,onDate==null?LocalDate.now():onDate);
        return new EligibilityResponse(id,reasons.isEmpty(),reasons);
    }
}
