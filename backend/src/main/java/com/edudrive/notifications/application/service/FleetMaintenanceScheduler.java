package com.edudrive.notifications.application.service;

import com.edudrive.fleet.domain.port.FleetInventory;
import com.edudrive.fleet.domain.model.VehicleStatus;
import java.time.LocalDate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Recherche périodiquement les échéances proches de la flotte et avertit les responsables. */
@Component
public class FleetMaintenanceScheduler {
    private final FleetInventory fleet;
    private final StaffNotificationService staff;
    public FleetMaintenanceScheduler(FleetInventory fleet, StaffNotificationService staff) {
        this.fleet = fleet; this.staff = staff;
    }
    /** Compare les seuils et les dates de la flotte aux échéances proches. */
    @Scheduled(fixedDelayString="${edudrive.fleet.reminder-delay-ms:3600000}")
    @Transactional
    public void check() {
        var soon = LocalDate.now().plusDays(30);
        for (var v : fleet.snapshot()) {
            if (v.status() == VehicleStatus.RETIRED) continue;
            if (v.nextMaintenanceAtKm() - v.odometerKm() <= 1000)
                staff.supervisors("MAINTENANCE", "Entretien proche", v.registration() + " : entretien à prévoir.",
                    "maintenance:" + v.id() + ":" + v.nextMaintenanceAtKm(), true);
            if (!v.inspectionUntil().isAfter(soon))
                staff.supervisors("INSPECTION", "Contrôle technique", v.registration() + " : échéance " + v.inspectionUntil(),
                    "inspection:" + v.id() + ":" + v.inspectionUntil(), true);
            if (!v.insuranceUntil().isAfter(soon))
                staff.supervisors("INSURANCE", "Assurance", v.registration() + " : échéance " + v.insuranceUntil(),
                    "insurance:" + v.id() + ":" + v.insuranceUntil(), true);
        }
    }
}
