package com.edudrive.dashboard.application.service;

import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleIncidentJpaRepository;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleJpaRepository;
import com.edudrive.dashboard.infrastructure.persistence.entity.ActivityProjectionEntity;
import com.edudrive.dashboard.infrastructure.persistence.repository.ActivityProjectionJpaRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.util.List;

/**
 * Application service for the dashboard module. It coordinates the module's use cases and business rules.
 */
@Service
public class DashboardService {
    private final VehicleJpaRepository vehicles;private final VehicleIncidentJpaRepository incidents;
    private final ActivityProjectionJpaRepository projections;private final ObjectMapper json;
    public DashboardService(VehicleJpaRepository vehicles,VehicleIncidentJpaRepository incidents,ActivityProjectionJpaRepository projections,ObjectMapper json){this.vehicles=vehicles;this.incidents=incidents;this.projections=projections;this.json=json;}
    /** Calculates current fleet counts and document/maintenance indicators for the dashboard. */
    @Transactional(readOnly=true)
    public FleetOverview fleetOverview(){
        List<VehicleEntity> all=vehicles.findAll();LocalDate today=LocalDate.now();
        return new FleetOverview(all.size(),count(all,VehicleStatus.AVAILABLE),count(all,VehicleStatus.IN_MAINTENANCE),
                count(all,VehicleStatus.OUT_OF_SERVICE),count(all,VehicleStatus.RETIRED),
                (int)all.stream().filter(v->v.getInsuranceValidFrom().isAfter(today)||v.getInsuranceValidUntil().isBefore(today)).count(),
                (int)all.stream().filter(v->v.getInspectionValidUntil().isBefore(today)).count(),
                (int)all.stream().filter(v->v.getOdometerKm()>=v.getNextMaintenanceAtKm()).count(),
                (int)all.stream().filter(v->incidents.existsByVehicleIdAndResolvedAtIsNull(v.getId())).count());
    }
    private int count(List<VehicleEntity> list,VehicleStatus status){return (int)list.stream().filter(v->v.getStatus()==status).count();}
    @Scheduled(fixedDelayString="${edudrive.dashboard.projection-delay-ms:300000}")
    /** Refreshes the persisted snapshot used as a lightweight activity projection. */
    @Transactional
    public void refreshFleetProjection(){
        FleetOverview projection=fleetOverview();
        projections.save(new ActivityProjectionEntity("fleet:current",java.time.Instant.now(),json.valueToTree(projection)));
    }
    /** Calculates current fleet counts and document/maintenance indicators for the dashboard. */
    public record FleetOverview(int total,int available,int inMaintenance,int outOfService,int retired,
                                int expiredInsurance,int expiredInspection,int maintenanceDue,int vehiclesWithOpenIncident){}
}
