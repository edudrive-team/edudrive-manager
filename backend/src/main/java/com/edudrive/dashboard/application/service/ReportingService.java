package com.edudrive.dashboard.application.service;

import com.edudrive.fleet.infrastructure.persistence.entity.VehicleEntity;
import com.edudrive.fleet.infrastructure.persistence.repository.VehicleJpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

/**
 * Application service for the dashboard module. It coordinates the module's use cases and business rules.
 */
@Service
public class ReportingService {
    private final VehicleJpaRepository vehicles;public ReportingService(VehicleJpaRepository vehicles){this.vehicles=vehicles;}
    /** Exports the current fleet as UTF-8 CSV and protects text cells from spreadsheet formula execution. */
    @Transactional(readOnly=true)
    public byte[] fleetCsv(){
        StringBuilder csv=new StringBuilder("registration,make,model,year,odometer_km,status,insurance_valid_from,insurance_valid_until,inspection_valid_until\r\n");
        List<VehicleEntity> all=vehicles.findAll();
        for(VehicleEntity v:all)csv.append(row(v.getRegistration())).append(',').append(row(v.getMake())).append(',').append(row(v.getModel())).append(',')
                .append(v.getYear()).append(',').append(v.getOdometerKm()).append(',').append(v.getStatus()).append(',')
                .append(v.getInsuranceValidFrom()).append(',').append(v.getInsuranceValidUntil()).append(',').append(v.getInspectionValidUntil()).append("\r\n");
        return csv.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }
    private String row(String value){
        String safe=value.matches("^[=+@-].*")?"'"+value:value;
        return "\""+safe.replace("\"","\"\"")+"\"";
    }
}
