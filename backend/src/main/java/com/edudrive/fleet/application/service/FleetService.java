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

/** Orchestre les véhicules, les relevés et les incidents. Les changements de disponibilité sont enregistrés avec leurs événements. */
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

    /** Crée la fiche et détermine son état initial à partir des échéances. */
    @Transactional
    public VehicleEntity register(VehicleRequest request) {
        LocalDate today=LocalDate.now();
        if(request.insuranceValidUntil().isBefore(request.insuranceValidFrom()))throw new IllegalArgumentException("La validité de l'assurance est incohérente");
        if (vehicles.existsByRegistrationIgnoreCase(request.registration())) {
            throw new IllegalArgumentException("Cette immatriculation existe déjà");
        }
        VehicleEntity vehicle=new VehicleEntity(request.registration(), request.make(), request.model(), request.year(),
                request.fuelType(), request.tankCapacityLiters(), request.odometerKm(), request.maintenanceIntervalKm(),
                request.insuranceValidFrom(), request.insuranceValidUntil(), request.inspectionValidUntil(), request.licenseCategory(), request.gearbox());
        if(request.insuranceValidFrom().isAfter(today)||request.insuranceValidUntil().isBefore(today)||request.inspectionValidUntil().isBefore(today))vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
        else if(request.odometerKm()>=vehicle.getNextMaintenanceAtKm())vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        return vehicles.save(vehicle);
    }

    /** Filtre les véhicules aptes à la réservation à la date demandée. */
    @Transactional(readOnly = true)
    public List<VehicleEntity> catalog(LocalDate date) {
        return vehicles.findAll().stream().filter(v -> eligibility(v.getId(), date).isEmpty()).toList();
    }

    @Transactional(readOnly = true)
    public List<VehicleEntity> list() { return vehicles.findAll(); }

    @Transactional(readOnly = true)
    public VehicleEntity get(UUID id) { return requireVehicle(id); }

    @Transactional(readOnly=true)
    public List<VehicleIncidentEntity> incidents(UUID vehicleId){requireVehicle(vehicleId);return incidents.findByVehicle_IdOrderByReportedAtDesc(vehicleId);}

    /** Applique un changement d'état manuel en conservant les règles de retrait et de remise en service. */
    @Transactional
    public VehicleEntity changeStatus(UUID vehicleId,VehicleStatus requested){
        VehicleEntity vehicle=requireVehicle(vehicleId);
        if(vehicle.getStatus()==VehicleStatus.RETIRED&&requested!=VehicleStatus.RETIRED)throw new IllegalStateException("Un véhicule retiré ne peut pas être réactivé");
        if(requested==VehicleStatus.AVAILABLE)throw new IllegalArgumentException("Le retour à disponible passe par la clôture de l'entretien ou de l'incident");
        vehicle.setStatus(requested);return vehicle;
    }

    /** Ajoute un relevé et met le véhicule en maintenance si le seuil kilométrique est atteint. */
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

    /** Enregistre l'incident, immobilise le véhicule et prépare le fait destiné aux autres modules. */
    @Transactional
    public VehicleIncidentEntity reportIncident(UUID vehicleId, String description, UUID reportedBy,
                                                UUID lessonReference, String idempotencyKey, String severity) {
        if(idempotencyKey==null||idempotencyKey.isBlank()||idempotencyKey.length()>100)throw new IllegalArgumentException("Clé d'idempotence obligatoire (100 caractères maximum)");
        // Un nouvel envoi de la même commande réutilise l'incident existant.
        var existing=incidents.findByIdempotencyKey(idempotencyKey);
        if(existing.isPresent()){
            if(!existing.get().getVehicleId().equals(vehicleId))throw new IllegalArgumentException("Clé d'idempotence réutilisée pour un autre véhicule");
            return existing.get();
        }
        VehicleEntity vehicle = requireVehicle(vehicleId);
        if(vehicle.getStatus()==VehicleStatus.RETIRED)throw new IllegalStateException("Véhicule retiré du parc");
        Instant now = Instant.now();
        VehicleIncidentEntity incident = incidents.save(new VehicleIncidentEntity(vehicle, description, now,
                reportedBy, lessonReference, idempotencyKey, severity));
        // Le blocage et l'événement sont enregistrés dans la même transaction.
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

    /** Marque l'incident comme pris en charge. */
    @Transactional
    public VehicleIncidentEntity claimIncident(UUID vehicleId, UUID incidentId) {
        var incident = incidents.findById(incidentId).filter(i -> i.getVehicleId().equals(vehicleId))
            .orElseThrow(() -> new IllegalArgumentException("Incident introuvable"));
        incident.claim(Instant.now());
        return incident;
    }

    /** Résout l'incident puis recalcule l'état selon les autres blocages du véhicule. */
    @Transactional
    public VehicleIncidentEntity resolveIncident(UUID vehicleId, UUID incidentId) {
        VehicleEntity vehicle = requireVehicle(vehicleId);
        VehicleIncidentEntity incident = incidents.findById(incidentId)
                .filter(i -> i.getVehicle().getId().equals(vehicleId))
                .orElseThrow(() -> new IllegalArgumentException("Incident introuvable"));
        if (incident.getResolvedAt() != null) return incident;
        incident.resolve(Instant.now());
        if(vehicle.getStatus()==VehicleStatus.RETIRED)return incident;
        // Un autre incident ou une échéance peut encore empêcher la remise en service.
        boolean open=incidents.existsByVehicle_IdAndResolvedAtIsNull(vehicleId);
        // Une échéance datée ou kilométrique suffit à rendre l'entretien dû.
        boolean maintenanceDue=maintenances.findByVehicle_IdAndCompletedAtIsNull(vehicleId).stream().anyMatch(m->
                (m.getDueDate()!=null&&!m.getDueDate().isAfter(LocalDate.now()))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=vehicle.getOdometerKm()));
        boolean docsExpired=vehicle.getInsuranceValidFrom().isAfter(LocalDate.now())||vehicle.getInsuranceValidUntil().isBefore(LocalDate.now())||vehicle.getInspectionValidUntil().isBefore(LocalDate.now());
        boolean repairOpen=repairs.existsByVehicle_IdAndClosedAtIsNull(vehicleId);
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
        return readings.findTop100ByVehicle_IdOrderByRecordedAtDesc(vehicleId);
    }

    /** Retourne les motifs de blocage pour la date demandée. */
    @Transactional(readOnly = true)
    public List<String> eligibility(UUID vehicleId, LocalDate onDate) {
        VehicleEntity vehicle = requireVehicle(vehicleId);
        boolean maintenanceDue=maintenances.findByVehicle_IdAndCompletedAtIsNull(vehicleId).stream().anyMatch(m->
                (m.getDueDate()!=null&&!m.getDueDate().isAfter(onDate))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=vehicle.getOdometerKm()));
        return maintenancePolicy.eligibilityReasons(vehicle, onDate,
                incidents.existsByVehicle_IdAndResolvedAtIsNull(vehicleId),repairs.existsByVehicle_IdAndClosedAtIsNull(vehicleId),maintenanceDue);
    }

    /** Vérifie périodiquement les échéances et les blocages de la flotte. */
    @Scheduled(fixedDelayString="${edudrive.fleet.block-refresh-ms:60000}")
    @Transactional
    public void refreshAutomaticBlocks() {
        LocalDate today = LocalDate.now();
        for (VehicleEntity vehicle : vehicles.findAll()) {
            if (vehicle.getStatus() == VehicleStatus.RETIRED) continue;
            boolean docsExpired = !vehicle.isInspectionPassed() || vehicle.getInsuranceValidFrom().isAfter(today)||vehicle.getInsuranceValidUntil().isBefore(today)
                    || vehicle.getInspectionValidUntil().isBefore(today);
            boolean openIncident = incidents.existsByVehicle_IdAndResolvedAtIsNull(vehicle.getId());
            boolean openRepair = repairs.existsByVehicle_IdAndClosedAtIsNull(vehicle.getId());
            boolean explicitMaintenanceDue=maintenances.findByVehicle_IdAndCompletedAtIsNull(vehicle.getId()).stream().anyMatch(m->
                    (m.getDueDate()!=null&&!m.getDueDate().isAfter(today))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=vehicle.getOdometerKm()));
            if (openIncident || docsExpired) vehicle.setStatus(VehicleStatus.OUT_OF_SERVICE);
            else if (openRepair||vehicle.getOdometerKm() >= vehicle.getNextMaintenanceAtKm()||explicitMaintenanceDue) vehicle.setStatus(VehicleStatus.IN_MAINTENANCE);
        }
    }

    private VehicleEntity requireVehicle(UUID id) {
        return vehicles.findById(id).orElseThrow(() -> new IllegalArgumentException("Véhicule introuvable: " + id));
    }
}
