package com.edudrive.fleet.web.controller;

import com.edudrive.fleet.application.service.FleetRecordsService;
import com.edudrive.fleet.infrastructure.persistence.entity.*;
import com.edudrive.fleet.web.dto.*;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;import java.util.List;import java.util.Map;import java.util.UUID;

/**
 * REST controller for the fleet module. It translates HTTP input into application calls and serializes the returned data.
 */
@RestController @RequestMapping("/api/fleet/vehicles/{vehicleId}")
public class FleetRecordsController {
    private final FleetRecordsService records;public FleetRecordsController(FleetRecordsService records){this.records=records;}
    /** HTTP GET endpoint for /maintenance. */
    @GetMapping("/maintenance") public List<MaintenanceResponse> maintenance(@PathVariable("vehicleId") UUID vehicleId){return records.maintenance(vehicleId).stream().map(MaintenanceResponse::from).toList();}
    /** HTTP POST endpoint for /maintenance. */
    @PostMapping("/maintenance") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> schedule(@PathVariable("vehicleId") UUID vehicleId,@Valid @RequestBody MaintenanceRequest request){
        MaintenanceEntity result=records.scheduleMaintenance(vehicleId,request.dueDate(),request.dueOdometerKm(),request.description());return Map.of("id",result.getId());
    }
    /** HTTP POST endpoint for /maintenance/{maintenanceId}/complete. */
    @PostMapping("/maintenance/{maintenanceId}/complete") public Map<String,String> complete(@PathVariable("vehicleId") UUID vehicleId,@PathVariable("maintenanceId") UUID maintenanceId){
        records.completeMaintenance(vehicleId,maintenanceId);return Map.of("status","completed");
    }
    /** HTTP POST endpoint for /insurance. */
    @PostMapping("/insurance") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> insurance(@PathVariable("vehicleId") UUID vehicleId,@Valid @RequestBody InsuranceRequest request){
        InsuranceEntity result=records.addInsurance(vehicleId,request.insurer(),request.policyNumber(),request.validFrom(),request.validUntil(),request.documentKey());return Map.of("id",result.getId());
    }
    /** HTTP GET endpoint for /insurance. */
    @GetMapping("/insurance") public List<InsuranceResponse> insurances(@PathVariable("vehicleId") UUID vehicleId){return records.insurance(vehicleId).stream().map(InsuranceResponse::from).toList();}
    /** HTTP POST endpoint for /inspections. */
    @PostMapping("/inspections") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> inspection(@PathVariable("vehicleId") UUID vehicleId,@Valid @RequestBody InspectionRequest request){
        TechnicalInspectionEntity result=records.addInspection(vehicleId,request.inspectedAt(),request.validUntil(),request.result(),request.documentKey());return Map.of("id",result.getId());
    }
    /** HTTP GET endpoint for /inspections. */
    @GetMapping("/inspections") public List<InspectionResponse> inspections(@PathVariable("vehicleId") UUID vehicleId){return records.inspections(vehicleId).stream().map(InspectionResponse::from).toList();}
    /** HTTP POST endpoint for /repairs. */
    @PostMapping("/repairs") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,UUID> repair(@PathVariable("vehicleId") UUID vehicleId,@Valid @RequestBody RepairRequest request){
        RepairEntity result=records.openRepair(vehicleId,request.incidentId(),request.description());return Map.of("id",result.getId());
    }
    /** HTTP GET endpoint for /repairs. */
    @GetMapping("/repairs") public List<RepairResponse> repairs(@PathVariable("vehicleId") UUID vehicleId){return records.repairs(vehicleId).stream().map(RepairResponse::from).toList();}
    /** HTTP POST endpoint for /repairs/{repairId}/complete. */
    @PostMapping("/repairs/{repairId}/complete") public Map<String,String> closeRepair(@PathVariable("vehicleId") UUID vehicleId,@PathVariable("repairId") UUID repairId,@RequestBody(required=false) Map<String,BigDecimal> request){
        records.closeRepair(vehicleId,repairId,request==null?null:request.get("costAmount"));return Map.of("status","completed");
    }
}
