package com.edudrive.dashboard.application.service;

import com.edudrive.booking.domain.model.Lesson;
import com.edudrive.booking.domain.model.LessonStatus;
import com.edudrive.booking.domain.port.LessonRepository;
import com.edudrive.fleet.domain.model.VehicleStatus;
import com.edudrive.fleet.domain.port.FleetInventory;
import com.edudrive.users.domain.model.StudentStatus;
import com.edudrive.users.domain.port.AccountDirectory;
import java.time.*;
import java.util.*;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Agrège les données publiques de flotte, de planning et de comptes pour les indicateurs de supervision. */
@Service
public class DashboardService {
    private final FleetInventory fleet;
    private final LessonRepository lessons;
    private final ObjectProvider<AccountDirectory> accounts;
    private final ZoneId zone;
    public DashboardService(FleetInventory fleet, LessonRepository lessons,
            ObjectProvider<AccountDirectory> accounts, @Value("${edudrive.school-zone:Africa/Casablanca}") String zone) {
        this.fleet = fleet; this.lessons = lessons; this.accounts = accounts; this.zone = ZoneId.of(zone);
    }
    public record FleetOverview(int total, long available, long inMaintenance, long outOfService,
            long retired, long expiredInsurance, long expiredInspection, long maintenanceDue) {}
    public record Day(LocalDate date, long lessons, long completed, long absent, long cancelled) {}
    public record Resource(UUID id, long plannedMinutes, long completedMinutes, Double utilizationPercent) {}
    public record TimeSlot(int dayOfWeek, int hour, long lessons) {}
    public record Activity(LocalDate from, LocalDate to, Long activeStudents, long lessonsToday,
            long planned, long completed, long cancelled, long absent, long deliveredMinutes,
            Double noShowPercent, List<Day> days, List<Resource> vehicles, List<Resource> instructors,
            List<TimeSlot> heatmap) {}

    /** Compte les véhicules par état et les échéances dépassées. */
    @Transactional(readOnly = true)
    public FleetOverview fleetOverview() {
        var all = fleet.snapshot();
        var today = LocalDate.now(zone);
        return new FleetOverview(all.size(),
            all.stream().filter(v -> v.status() == VehicleStatus.AVAILABLE).count(),
            all.stream().filter(v -> v.status() == VehicleStatus.IN_MAINTENANCE).count(),
            all.stream().filter(v -> v.status() == VehicleStatus.OUT_OF_SERVICE).count(),
            all.stream().filter(v -> v.status() == VehicleStatus.RETIRED).count(),
            all.stream().filter(v -> today.isBefore(v.insuranceFrom()) || today.isAfter(v.insuranceUntil())).count(),
            all.stream().filter(v -> today.isAfter(v.inspectionUntil())).count(),
            all.stream().filter(v -> v.odometerKm() >= v.nextMaintenanceAtKm()).count());
    }
    /** Agrège les leçons de la période, les absences et les minutes dispensées. */
    @Transactional(readOnly = true)
    public Activity activity(LocalDate from, LocalDate to) {
        if (from == null || to == null || to.isBefore(from) || ChronoUnitDays(from, to) > 366)
            throw new IllegalArgumentException("Période invalide, 366 jours maximum.");
        // Les dates de l'interface sont converties dans le fuseau de l'école.
        var start = from.atStartOfDay(zone).toOffsetDateTime();
        var end = to.plusDays(1).atStartOfDay(zone).toOffsetDateTime();
        var rows = lessons.search(start, end, null, null, null).stream()
            .filter(l -> l.getStatus() != LessonStatus.REQUESTED).toList();
        var today = LocalDate.now(zone);
        long todayCount = lessons.search(today.atStartOfDay(zone).toOffsetDateTime(),
            today.plusDays(1).atStartOfDay(zone).toOffsetDateTime(), null, null, null).stream()
            .filter(l -> l.getStatus() != LessonStatus.CANCELLED && l.getStatus() != LessonStatus.REQUESTED).count();
        long completed = count(rows, LessonStatus.COMPLETED);
        long absent = count(rows, LessonStatus.ABSENT);
        long cancelled = count(rows, LessonStatus.CANCELLED);
        long delivered = rows.stream().filter(l -> l.getStatus() == LessonStatus.COMPLETED)
            .mapToLong(this::actualMinutes).sum();
        // Construit une série quotidienne, y compris pour les jours sans leçon.
        var days = new ArrayList<Day>();
        for (var d = from; !d.isAfter(to); d = d.plusDays(1)) {
            var date = d;
            var daily = rows.stream().filter(l -> l.getStartTime().atZoneSameInstant(zone).toLocalDate().equals(date)).toList();
            days.add(new Day(date, daily.size(), count(daily, LessonStatus.COMPLETED),
                count(daily, LessonStatus.ABSENT), count(daily, LessonStatus.CANCELLED)));
        }
        Long students = accounts.getIfAvailable() == null ? null : accounts.getIfAvailable().searchStudents(
            new AccountDirectory.StudentSearch(null, StudentStatus.ACTIVE, null, null, 0, 1)).total();
        return new Activity(from, to, students, todayCount, rows.size() - cancelled, completed, cancelled,
            absent, delivered, completed + absent == 0 ? null : 100.0 * absent / (completed + absent),
            days, resources(rows, true, start, end), resources(rows, false, start, end), heatmap(rows));
    }
    /** Compte les débuts de leçon par jour et heure locale sur la période. */
    private List<TimeSlot> heatmap(List<Lesson> rows) {
        long[][] counts = new long[7][24];
        for (var lesson : rows) {
            if (lesson.getStatus() == LessonStatus.CANCELLED || lesson.getStatus() == LessonStatus.REQUESTED) continue;
            var local = lesson.getStartTime().atZoneSameInstant(zone);
            counts[local.getDayOfWeek().getValue() - 1][local.getHour()]++;
        }
        var slots = new ArrayList<TimeSlot>(168);
        for (int day = 0; day < 7; day++)
            for (int hour = 0; hour < 24; hour++) slots.add(new TimeSlot(day + 1, hour, counts[day][hour]));
        return List.copyOf(slots);
    }
    private static long ChronoUnitDays(LocalDate a, LocalDate b) {
        return java.time.temporal.ChronoUnit.DAYS.between(a, b) + 1;
    }
    private long count(List<Lesson> rows, LessonStatus status) {
        return rows.stream().filter(l -> l.getStatus() == status).count();
    }
    /** Calcule la durée réelle d'une leçon lorsque ses deux horodatages sont disponibles. */
    private long actualMinutes(Lesson l) {
        return l.getActualStartTime() == null || l.getActualEndTime() == null ? 0 :
            Duration.between(l.getActualStartTime(), l.getActualEndTime()).toMinutes();
    }
    /** Calcule les minutes planifiées par ressource et leur part dans la durée calendaire. */
    private List<Resource> resources(List<Lesson> rows, boolean vehicle, OffsetDateTime start, OffsetDateTime end) {
        Map<UUID, long[]> totals = new TreeMap<>();
        for (var l : rows) {
            UUID id = vehicle ? l.getVehicleId() : l.getInstructorId();
            if (id == null || l.getStatus() == LessonStatus.CANCELLED) continue;
            var a = l.getStartTime().isBefore(start) ? start : l.getStartTime();
            var b = l.getEndTime().isAfter(end) ? end : l.getEndTime();
            long minutes = Math.max(0, Duration.between(a, b).toMinutes());
            var total = totals.computeIfAbsent(id, k -> new long[2]);
            total[0] += minutes;
            if (l.getStatus() == LessonStatus.COMPLETED) total[1] += actualMinutes(l);
        }
        // Le dénominateur utilise les minutes calendaires de la période.
        long available = Duration.between(start, end).toMinutes();
        return totals.entrySet().stream().map(e -> new Resource(e.getKey(), e.getValue()[0], e.getValue()[1],
            available == 0 ? null : 100.0 * e.getValue()[0] / available)).toList();
    }
}
