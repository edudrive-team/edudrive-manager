package com.edudrive.fleet.application.service;

import com.edudrive.fleet.domain.model.ReadingSource;
import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.infrastructure.persistence.entity.FleetOutboxEntity;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleIncidentEntity;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleReadingEntity;
import com.edudrive.fleet.infrastructure.persistence.repository.FleetOutboxJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleIncidentJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleReadingJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.repository.MaintenanceJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.repository.RepairJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.entity.MaintenanceEntity;
import com.edudrive.fleet.web.dto.VehicleRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.scheduling.annotation.Scheduled;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Application service for the fleet module. It coordinates the module's use cases and business rules.
 */
@Service
public class FleetService {
    private final VehicleJpaRepository vehicles;
    private final VehicleReadingJpaRepository readings;
    private final VehicleIncidentJpaRepository incidents;
    private final FleetOutboxJpaRepository outbox;
    private final MaintenancePolicy maintenancePolicy;
    private final ObjectMapper objectMapper;
    private final MaintenanceJpaRepository maintenances;
    private final RepairJpaRepository repairs;

    public FleetService(VehicleJpaRepository vehicles, VehicleReadingJpaRepository readings,
                        VehicleIncidentJpaRepository incidents, FleetOutboxJpaRepository outbox,
                        MaintenancePolicy maintenancePolicy, ObjectMapper objectMapper, MaintenanceJpaRepository maintenances, RepairJpaRepository repairs) {
        this.vehicles = vehicles; this.readings = readings; this.incidents = incidents;
        this.outbox = outbox; this.maintenancePolicy = maintenancePolicy;
        this.objectMapper = objectMapper;
        this.maintenances = maintenances;
        this.repairs = repairs;
    }

    /** Creates a vehicle and derives its initial availability from its documents and maintenance odometer. */
    @Transactional
    public VehicleEntity register(VehicleRequest request) {
        LocalDate today=LocalDate.now();
        if(request.insuranceValidUntil().isBefore(request.insuranceValidFrom()))throw new IllegalArgumentException("La validité de l'assurance est incohérente");
        if (vehicles.existsByRegistrationIgnoreCase(request.registration())) {
            throw new IllegalArgumentException("Cette immatriculation existe déjà");
        }
        VehicleEntity vehicle=new VehicleEntity(request.registration(), request.make(), request.model(), request.year(),
                request.fuelType(), request.tankCapacityLiters(), request.odometerKm(), request.maintenanceIntervalKm(),
                request.insuranceValidFrom(), request.insuranceValidUntil(), request.inspectionValidUntil());
        if(request.insuranceValidFrom().isAfter(today)||request.insuranceValidUntil().isBefore(today)||request.inspectionValidUntil().isBefore(today))vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
        else if(request.odometerKm()>=vehicle.getNextMaintenanceAtKm())vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        return vehicles.save(vehicle);
    }

    @Transactional(readOnly = true)
    public List<VehicleEntity> list() { return vehicles.findAll(); }

    @Transactional(readOnly = true)
    public VehicleEntity get(UUID id) { return requireVehicle(id); }

    @Transactional(readOnly=true)
    public List<VehicleIncidentEntity> incidents(UUID vehicleId){requireVehicle(vehicleId);return incidents.findByVehicleIdOrderByReportedAtDesc(vehicleId);}

    @Transactional
    public VehicleEntity changeStatus(UUID vehicleId,VehicleStatus requested){
        VehicleEntity vehicle=requireVehicle(vehicleId);
        if(vehicle.getStatus()==VehicleStatus.RETIRED&&requested!=VehicleStatus.RETIRED)throw new IllegalStateException("Un véhicule retiré ne peut pas être réactivé");
        if(requested==VehicleStatus.AVAILABLE)throw new IllegalArgumentException("Le retour à disponible passe par la clôture de l'entretien ou de l'incident");
        vehicle.setStatus(requested);return vehicle;
    }

    /** Validates a new reading, advances the odometer, and blocks the vehicle when scheduled maintenance becomes due. */
    @Transactional
    public VehicleReadingEntity recordReading(UUID vehicleId, Instant recordedAt, int odometerKm,
                                               BigDecimal fuelLiters, ReadingSource source, String note) {
        VehicleEntity vehicle = requireVehicle(vehicleId);
        if (vehicle.getStatus() == VehicleStatus.RETIRED) throw new IllegalStateException("Véhicule retiré du parc");
        if (odometerKm < vehicle.getOdometerKm()) throw new IllegalArgumentException("Le kilométrage ne peut pas diminuer");
        if (fuelLiters.signum() < 0 || fuelLiters.compareTo(vehicle.getTankCapacityLiters()) > 0) {
            throw new IllegalArgumentException("Quantité de carburant invalide pour ce réservoir");
        }
        vehicle.setOdometerKm(odometerKm);
        if (odometerKm >= vehicle.getNextMaintenanceAtKm() && vehicle.getStatus() == VehicleStatus.AVAILABLE) {
            vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        }
        return readings.save(new VehicleReadingEntity(vehicle, recordedAt, odometerKm, fuelLiters, source, note));
    }

    /** Stores the incident, blocks the vehicle, and writes the integration event in the same transaction. */
    @Transactional
    public VehicleIncidentEntity reportIncident(UUID vehicleId, String description, UUID reportedBy,
                                                UUID lessonReference, String idempotencyKey) {
        if(idempotencyKey==null||idempotencyKey.isBlank()||idempotencyKey.length()>100)throw new IllegalArgumentException("Clé d'idempotence obligatoire (100 caractères maximum)");
        var existing=incidents.findByIdempotencyKey(idempotencyKey);
        if(existing.isPresent()){
            if(!existing.get().getVehicleId().equals(vehicleId))throw new IllegalArgumentException("Clé d'idempotence réutilisée pour un autre véhicule");
            return existing.get();
        }
        VehicleEntity vehicle = requireVehicle(vehicleId);
        if(vehicle.getStatus()==VehicleStatus.RETIRED)throw new IllegalStateException("Véhicule retiré du parc");
        Instant now = Instant.now();
        VehicleIncidentEntity incident = incidents.save(new VehicleIncidentEntity(vehicle, description, now,
                reportedBy, lessonReference, idempotencyKey));
        vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
        String eventKey = "fleet.vehicle.unavailable:" + incident.getId();
        String payload;
        try {
            payload = objectMapper.writeValueAsString(Map.of("incidentId", incident.getId().toString(),
                    "reportedBy", reportedBy == null ? "" : reportedBy.toString(),
                    "lessonReference", lessonReference == null ? "" : lessonReference.toString(),
                    "registration", vehicle.getRegistration()));
        } catch (JsonProcessingException error) {
            throw new IllegalStateException("Could not serialize fleet event", error);
        }
        outbox.save(new FleetOutboxEntity("fleet.vehicle.unavailable", vehicleId, payload, now, eventKey));
        return incident;
    }

    /** Closes an incident and recomputes availability from all remaining mechanical and document restrictions. */
    @Transactional
    public VehicleIncidentEntity resolveIncident(UUID vehicleId, UUID incidentId) {
        VehicleEntity vehicle = requireVehicle(vehicleId);
        VehicleIncidentEntity incident = incidents.findById(incidentId)
                .filter(i -> i.getVehicle().getId().equals(vehicleId))
                .orElseThrow(() -> new IllegalArgumentException("Incident introuvable"));
        if (incident.getResolvedAt() != null) return incident;
        incident.resolve(Instant.now());
        if(vehicle.getStatus()==VehicleStatus.RETIRED)return incident;
        boolean open=incidents.existsByVehicleIdAndResolvedAtIsNull(vehicleId);
        boolean maintenanceDue=maintenances.findByVehicleIdAndCompletedAtIsNull(vehicleId).stream().anyMatch(m->
                (m.getDueDate()!=null&&!m.getDueDate().isAfter(LocalDate.now()))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=vehicle.getOdometerKm()));
        boolean docsExpired=vehicle.getInsuranceValidFrom().isAfter(LocalDate.now())||vehicle.getInsuranceValidUntil().isBefore(LocalDate.now())||vehicle.getInspectionValidUntil().isBefore(LocalDate.now());
        boolean repairOpen=repairs.existsByVehicleIdAndClosedAtIsNull(vehicleId);
        if(open||docsExpired)vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
        else if(repairOpen)vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        else if(maintenanceDue||vehicle.getOdometerKm()>=vehicle.getNextMaintenanceAtKm())vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        else vehicle.setStatus(VehicleStatus.AVAILABLE);
        String resolutionPayload;
        try{resolutionPayload=objectMapper.writeValueAsString(Map.of("incidentId",incidentId.toString(),"status",vehicle.getStatus().name(),"registration",vehicle.getRegistration()));}
        catch(JsonProcessingException error){throw new IllegalStateException("Could not serialize incident resolution",error);}
        outbox.save(new FleetOutboxEntity("fleet.incident.resolved",vehicleId,resolutionPayload,Instant.now(),"fleet.incident.resolved:"+incidentId));
        return incident;
    }

    @Transactional(readOnly = true)
    public List<VehicleReadingEntity> readings(UUID vehicleId) {
        requireVehicle(vehicleId);
        return readings.findTop100ByVehicleIdOrderByRecordedAtDesc(vehicleId);
    }

    /** Returns mechanical and document reasons why the vehicle cannot be assigned on the requested date. */
    @Transactional(readOnly = true)
    public List<String> eligibility(UUID vehicleId, LocalDate onDate) {
        VehicleEntity vehicle = requireVehicle(vehicleId);
        boolean maintenanceDue=maintenances.findByVehicleIdAndCompletedAtIsNull(vehicleId).stream().anyMatch(m->
                (m.getDueDate()!=null&&!m.getDueDate().isAfter(onDate))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=vehicle.getOdometerKm()));
        return maintenancePolicy.eligibilityReasons(vehicle, onDate,
                incidents.existsByVehicleIdAndResolvedAtIsNull(vehicleId),repairs.existsByVehicleIdAndClosedAtIsNull(vehicleId),maintenanceDue);
    }

    @Scheduled(fixedDelayString="${edudrive.fleet.block-refresh-ms:60000}")
    /** Periodically applies automatic restrictions for open incidents, expired documents, repairs, and due maintenance. */
    @Transactional
    public void refreshAutomaticBlocks() {
        LocalDate today = LocalDate.now();
        for (VehicleEntity vehicle : vehicles.findAll()) {
            if (vehicle.getStatus() == VehicleStatus.RETIRED) continue;
            boolean docsExpired = vehicle.getInsuranceValidFrom().isAfter(today)||vehicle.getInsuranceValidUntil().isBefore(today)
                    || vehicle.getInspectionValidUntil().isBefore(today);
            boolean openIncident = incidents.existsByVehicleIdAndResolvedAtIsNull(vehicle.getId());
            boolean openRepair = repairs.existsByVehicleIdAndClosedAtIsNull(vehicle.getId());
            boolean explicitMaintenanceDue=maintenances.findByVehicleIdAndCompletedAtIsNull(vehicle.getId()).stream().anyMatch(m->
                    (m.getDueDate()!=null&&!m.getDueDate().isAfter(today))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=vehicle.getOdometerKm()));
            if (openIncident || docsExpired) vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
            else if (openRepair||vehicle.getOdometerKm() >= vehicle.getNextMaintenanceAtKm()||explicitMaintenanceDue) vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        }
    }

    private VehicleEntity requireVehicle(UUID id) {
        return vehicles.findById(id).orElseThrow(() -> new IllegalArgumentException("Véhicule introuvable: " + id));
    }
}
