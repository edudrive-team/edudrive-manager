package com.edudrive.dashboard;

import com.edudrive.dashboard.application.service.DashboardService;
import com.edudrive.dashboard.application.service.ReportingService;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.fleet.domain.port.FleetInventory;
import com.edudrive.users.domain.port.AccountDirectory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.zip.ZipInputStream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/** Vérifie les indicateurs sans données et les formats d'export du tableau de bord. */
class M4DashboardTest {
    @Test @SuppressWarnings("unchecked")
    void emptyPeriodHasNoRateAndExports() throws Exception {
        var fleet = mock(FleetInventory.class);
        var lessons = mock(LessonRepository.class);
        var accounts = (ObjectProvider<AccountDirectory>) mock(ObjectProvider.class);
        when(fleet.snapshot()).thenReturn(List.of());
        when(lessons.search(any(), any(), any(), any(), any())).thenReturn(List.of());
        var dashboard = new DashboardService(fleet, lessons, accounts, "Africa/Casablanca");
        var day = LocalDate.of(2026, 12, 21);
        var activity = dashboard.activity(day, day);
        assertNull(activity.noShowPercent());
        assertEquals(1, activity.days().size());
        assertThrows(IllegalArgumentException.class, () -> dashboard.activity(day, day.minusDays(1)));
        var reports = new ReportingService(fleet);
        assertTrue(new String(reports.export(activity, "csv"), StandardCharsets.UTF_8).contains("2026-12-21"));
        assertTrue(new String(reports.export(activity, "pdf"), StandardCharsets.US_ASCII).startsWith("%PDF-1.4"));
        try (var zip = new ZipInputStream(new ByteArrayInputStream(reports.export(activity, "xlsx")))) {
            assertEquals("[Content_Types].xml", zip.getNextEntry().getName());
        }
    }
}
