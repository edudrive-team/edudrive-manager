package com.edudrive.dashboard;

import com.edudrive.dashboard.application.service.DashboardService;
import com.edudrive.dashboard.application.service.ReportingService;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.booking.domain.model.Lesson;
import com.edudrive.booking.domain.model.LessonStatus;
import com.edudrive.fleet.domain.port.FleetInventory;
import com.edudrive.users.domain.port.AccountDirectory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;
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
    void heatmapCountsLocalStartTimesAndExcludesCancellations() {
        var lessons = mock(LessonRepository.class);
        var confirmed = mock(Lesson.class);
        var cancelled = mock(Lesson.class);
        var start = OffsetDateTime.parse("2026-12-21T09:00:00Z");
        when(confirmed.getStatus()).thenReturn(LessonStatus.CONFIRMED);
        when(confirmed.getStartTime()).thenReturn(start);
        when(confirmed.getEndTime()).thenReturn(start.plusHours(1));
        when(cancelled.getStatus()).thenReturn(LessonStatus.CANCELLED);
        when(cancelled.getStartTime()).thenReturn(start);
        when(lessons.search(any(), any(), any(), any(), any())).thenReturn(List.of(confirmed, cancelled));
        var dashboard = new DashboardService(mock(FleetInventory.class), lessons,
            (ObjectProvider<AccountDirectory>) mock(ObjectProvider.class), "UTC");
        var slots = dashboard.activity(start.toLocalDate(), start.toLocalDate()).heatmap();
        assertEquals(168, slots.size());
        assertEquals(1, slots.stream().filter(s -> s.dayOfWeek() == 1 && s.hour() == 9).findFirst().orElseThrow().lessons());
        assertEquals(1, slots.stream().mapToLong(DashboardService.TimeSlot::lessons).sum());
    }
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
