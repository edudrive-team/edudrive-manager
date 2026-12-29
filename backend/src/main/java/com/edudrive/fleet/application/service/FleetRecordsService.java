package com.edudrive.fleet.application.service;

import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.infrastructure.persistence.entity.*;
import com.edudrive.fleet.infrastructure.persistence.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant; import java.time.LocalDate; import java.util.List; import java.util.UUID;

/** Gère les échéances d'entretien, les assurances, les contrôles et les réparations. */
@Service
public class FleetRecordsService {
    private final VehicleJpaRepository vehicles; private final MaintenanceJpaRepository maintenance;
    private final InsuranceJpaRepository insurance; private final TechnicalInspectionJpaRepository inspections;
    private final RepairJpaRepository repairs; private final VehicleIncidentJpaRepository incidents;
    public FleetRecordsService(VehicleJpaRepository vehicles,MaintenanceJpaRepository maintenance,InsuranceJpaRepository insurance,
                               TechnicalInspectionJpaRepository inspections,RepairJpaRepository repairs,VehicleIncidentJpaRepository incidents){
        this.vehicles=vehicles;this.maintenance=maintenance;this.insurance=insurance;this.inspections=inspections;this.repairs=repairs;this.incidents=incidents;
    }
    @Transactional public MaintenanceEntity scheduleMaintenance(UUID vehicleId,LocalDate dueDate,Integer dueKm,String description){
        if(dueDate==null&&dueKm==null)throw new IllegalArgumentException("Une échéance par date ou kilométrage est requise");
        VehicleEntity v=requireVehicle(vehicleId);
        boolean dueNow=(dueDate!=null&&!dueDate.isAfter(LocalDate.now()))||(dueKm!=null&&dueKm<=v.getOdometerKm());
        if(dueNow&&v.getStatus()==VehicleStatus.AVAILABLE)v.setStatus(VehicleStatus.IN_MAINTENANCE);
        return maintenance.save(new MaintenanceEntity(v,dueDate,dueKm,description));
    }
    @Transactional public MaintenanceEntity completeMaintenance(UUID vehicleId,UUID maintenanceId){
        VehicleEntity v=requireVehicle(vehicleId); MaintenanceEntity m=maintenance.findById(maintenanceId).filter(x->x.getVehicle().getId().equals(vehicleId)).orElseThrow(()->new IllegalArgumentException("Entretien introuvable"));
        if(v.getStatus()==VehicleStatus.RETIRED)throw new IllegalStateException("Véhicule retiré du parc");
        if(m.getCompletedAt()!=null)return m; m.complete(Instant.now(),v.getOdometerKm());v.completeMaintenance();
        restoreIfReady(v);
        return m;
    }
    @Transactional public InsuranceEntity addInsurance(UUID vehicleId,String insurer,String policy,LocalDate from,LocalDate until,String documentKey){
        if(until.isBefore(from))throw new IllegalArgumentException("La date d'expiration précède la date de début");
        VehicleEntity v=requireVehicle(vehicleId);if(v.getStatus()==VehicleStatus.RETIRED)throw new IllegalStateException("Véhicule retiré du parc");v.setDocuments(from,until,v.getInspectionValidUntil());
        restoreIfReady(v);
        return insurance.save(new InsuranceEntity(v,insurer,policy,from,until,documentKey));
    }
    @Transactional public TechnicalInspectionEntity addInspection(UUID vehicleId,LocalDate inspectedAt,LocalDate validUntil,String result,String documentKey){
        if(validUntil.isBefore(inspectedAt))throw new IllegalArgumentException("La validité précède l'inspection");
        if(inspectedAt.isAfter(LocalDate.now()))throw new IllegalArgumentException("La date d'inspection ne peut pas être future");
        VehicleEntity v=requireVehicle(vehicleId);if(v.getStatus()==VehicleStatus.RETIRED)throw new IllegalStateException("Véhicule retiré du parc");v.setDocuments(v.getInsuranceValidFrom(),v.getInsuranceValidUntil(),validUntil);
        v.setInspectionPassed("PASSED".equals(result));
        TechnicalInspectionEntity inspection=inspections.save(new TechnicalInspectionEntity(v,inspectedAt,validUntil,result,documentKey));
        if(!"PASSED".equals(result))v.setStatus(VehicleStatus.OUT_OF_SERVICE);else restoreIfReady(v);
        return inspection;
    }
    @Transactional public RepairEntity openRepair(UUID vehicleId,UUID incidentId,String description){
        VehicleEntity v=requireVehicle(vehicleId);VehicleIncidentEntity incident=incidentId==null?null:incidents.findById(incidentId).filter(i->i.getVehicle().getId().equals(vehicleId)).orElseThrow(()->new IllegalArgumentException("Incident introuvable"));
        if(v.getStatus()!=VehicleStatus.RETIRED){
            v.setStatus(incidents.existsByVehicle_IdAndResolvedAtIsNull(vehicleId)?VehicleStatus.OUT_OF_SERVICE:VehicleStatus.IN_MAINTENANCE);
        }
        return repairs.save(new RepairEntity(v,incident,description));
    }
    @Transactional(readOnly=true) public List<MaintenanceEntity> maintenance(UUID vehicleId){requireVehicle(vehicleId);return maintenance.findByVehicle_IdOrderByCreatedAtDesc(vehicleId);}
    @Transactional(readOnly=true) public List<InsuranceEntity> insurance(UUID vehicleId){requireVehicle(vehicleId);return insurance.findByVehicle_IdOrderByValidUntilDesc(vehicleId);}
    @Transactional(readOnly=true) public List<TechnicalInspectionEntity> inspections(UUID vehicleId){requireVehicle(vehicleId);return inspections.findByVehicle_IdOrderByValidUntilDesc(vehicleId);}
    @Transactional(readOnly=true) public List<RepairEntity> repairs(UUID vehicleId){requireVehicle(vehicleId);return repairs.findByVehicle_IdOrderByOpenedAtDesc(vehicleId);}
    @Transactional public RepairEntity closeRepair(UUID vehicleId,UUID repairId,java.math.BigDecimal cost){
        requireVehicle(vehicleId);RepairEntity repair=repairs.findById(repairId).filter(r->r.getVehicleId().equals(vehicleId)).orElseThrow(()->new IllegalArgumentException("Réparation introuvable"));
        if(cost!=null&&cost.signum()<0)throw new IllegalArgumentException("Le coût ne peut pas être négatif");
        repair.close(Instant.now(),cost);restoreIfReady(requireVehicle(vehicleId));return repair;
    }
    private void restoreIfReady(VehicleEntity v){
        if(v.getStatus()==VehicleStatus.RETIRED||incidents.existsByVehicle_IdAndResolvedAtIsNull(v.getId())||repairs.existsByVehicle_IdAndClosedAtIsNull(v.getId()))return;
        boolean maintenanceDue=v.getOdometerKm()>=v.getNextMaintenanceAtKm()||maintenance.findByVehicle_IdAndCompletedAtIsNull(v.getId()).stream().anyMatch(m->
                (m.getDueDate()!=null&&!m.getDueDate().isAfter(LocalDate.now()))||(m.getDueOdometerKm()!=null&&m.getDueOdometerKm()<=v.getOdometerKm()));
        if(v.isInspectionPassed()&&!v.getInsuranceValidFrom().isAfter(LocalDate.now())&&!v.getInsuranceValidUntil().isBefore(LocalDate.now())&&!v.getInspectionValidUntil().isBefore(LocalDate.now())&&!maintenanceDue)v.setStatus(VehicleStatus.AVAILABLE);
    }
    private VehicleEntity requireVehicle(UUID id){return vehicles.findById(id).orElseThrow(()->new IllegalArgumentException("Véhicule introuvable: "+id));}
}
