package com.edudrive.fleet;

import com.edudrive.fleet.infrastructure.persistence.entity.*;
import com.edudrive.fleet.infrastructure.persistence.repository.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.parser.PartTree;

/** Détecte au démarrage des tests les chemins dérivés invalides. */
class FleetRepositoryPathsTest {
    @Test void derivedQueriesResolveAgainstEntityProperties() {
        var repositories = Map.of(
            RepairJpaRepository.class, RepairEntity.class,
            MaintenanceJpaRepository.class, MaintenanceEntity.class,
            InsuranceJpaRepository.class, InsuranceEntity.class,
            TechnicalInspectionJpaRepository.class, TechnicalInspectionEntity.class,
            VehicleIncidentJpaRepository.class, VehicleIncidentEntity.class,
            VehicleReadingJpaRepository.class, VehicleReadingEntity.class);
        repositories.forEach((repository, entity) -> {
            for (var method : repository.getDeclaredMethods()) {
                String name = method.getName();
                if (method.getAnnotation(Query.class) == null && (name.startsWith("find") || name.startsWith("exists")))
                    new PartTree(name, entity);
            }
        });
    }
}
