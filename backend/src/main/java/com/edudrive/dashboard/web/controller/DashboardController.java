package com.edudrive.dashboard.web.controller;

import com.edudrive.dashboard.application.service.DashboardService;
import com.edudrive.dashboard.application.service.ReportingService;
import com.edudrive.dashboard.application.service.PedagogicalDashboardService;
import java.time.LocalDate;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

/** Expose les indicateurs et les téléchargements de rapports de supervision. */
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {
    private final DashboardService dashboard;
    private final ReportingService reports;
    private final PedagogicalDashboardService pedagogy;
    public DashboardController(DashboardService dashboard, ReportingService reports, PedagogicalDashboardService pedagogy) {
        this.dashboard = dashboard; this.reports = reports; this.pedagogy = pedagogy;
    }
    /** Retourne la synthèse pédagogique actuelle des élèves actifs. */
    @GetMapping("/pedagogy") public PedagogicalDashboardService.Summary pedagogy() { return pedagogy.current(); }
    /** Retourne les compteurs de flotte. */
    /** Retourne les indicateurs pour les dates choisies. */
    @GetMapping("/fleet") public DashboardService.FleetOverview fleet() { return dashboard.fleetOverview(); }
    @GetMapping("/activity") public DashboardService.Activity activity(@RequestParam LocalDate from, @RequestParam LocalDate to) {
        return dashboard.activity(from, to);
    }
    /** Télécharge les fiches de flotte en CSV. */
    @GetMapping("/fleet.csv") public ResponseEntity<byte[]> fleetCsv() {
        return download(reports.fleetCsv(), "fleet.csv", "text/csv; charset=utf-8");
    }
    /** Télécharge le rapport dans le format demandé. */
    @GetMapping("/reports") public ResponseEntity<byte[]> report(@RequestParam LocalDate from,
            @RequestParam LocalDate to, @RequestParam String format) {
        var data = reports.export(dashboard.activity(from, to), format);
        String type = switch (format.toLowerCase(java.util.Locale.ROOT)) {
            case "pdf" -> "application/pdf";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            default -> "text/csv; charset=utf-8";
        };
        return download(data, "activite." + format.toLowerCase(java.util.Locale.ROOT), type);
    }
    private ResponseEntity<byte[]> download(byte[] data, String filename, String type) {
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename)
            .contentType(MediaType.parseMediaType(type)).body(data);
    }
}
