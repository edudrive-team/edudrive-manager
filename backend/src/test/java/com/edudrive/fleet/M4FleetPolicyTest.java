package com.edudrive.fleet;

import com.edudrive.fleet.application.service.MaintenancePolicy;
import com.edudrive.fleet.domain.model.FuelType;
import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

/** Vérifie les règles d'aptitude et les seuils d'entretien des véhicules. */
class M4FleetPolicyTest {
    private final LocalDate date = LocalDate.of(2026, 12, 21);
    private VehicleEntity vehicle() {
        return new VehicleEntity("123-A-6", "Dacia", "Sandero", 2024, FuelType.GASOLINE,
            new BigDecimal("50"), 1000, 10000, date.minusDays(1), date.plusDays(1),
            date.plusDays(1), "B", "MANUAL");
    }
    @Test void availableWithinDocumentDates() {
        assertTrue(new MaintenancePolicy().eligibilityReasons(vehicle(), date.plusDays(1), false, false, false).isEmpty());
    }
    @Test void overdueDocumentsAndIncidentsBlock() {
        var v = vehicle();
        v.setStatus(VehicleStatus.OUT_OF_SERVICE);
        var reasons = new MaintenancePolicy().eligibilityReasons(v, date.plusDays(2), true, false, true);
        assertEquals(5, reasons.size());
    }
    @Test void maintenanceMovesNextThreshold() {
        var v = vehicle();
        v.setOdometerKm(11000);
        assertFalse(new MaintenancePolicy().eligibilityReasons(v, date, false, false, false).isEmpty());
        v.completeMaintenance();
        assertEquals(21000, v.getNextMaintenanceAtKm());
    }
}
