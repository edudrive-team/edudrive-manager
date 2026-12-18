package com.edudrive.dashboard.web.controller;

import com.edudrive.dashboard.application.service.DashboardService;
import com.edudrive.dashboard.application.service.ReportingService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller for the dashboard module. It translates HTTP input into application calls and serializes the returned data.
 */
@RestController @RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;private final ReportingService reports;
    public DashboardController(DashboardService dashboard,ReportingService reports){this.dashboard=dashboard;this.reports=reports;}
    /** HTTP GET endpoint for /fleet. */
    @GetMapping("/fleet") public DashboardService.FleetOverview fleet(){return dashboard.fleetOverview();}
    /** HTTP GET endpoint for the controller base route. */
    @GetMapping(value="/fleet.csv",produces="text/csv") public ResponseEntity<byte[]> fleetCsv(){
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=edudrive-fleet.csv")
                .contentType(MediaType.parseMediaType("text/csv; charset=utf-8")).body(reports.fleetCsv());
    }
}
