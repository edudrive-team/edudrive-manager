// pedagogy/web/controller/LessonSessionController.java
package com.edudrive.pedagogy.web.controller;

import static com.edudrive.users.domain.model.UserRole.*;

import com.edudrive.pedagogy.application.service.*;
import com.edudrive.pedagogy.domain.model.TrackPoint;
import com.edudrive.pedagogy.domain.port.LessonReadPort;
import com.edudrive.pedagogy.infrastructure.persistence.entity.GpsConsentEntity;
import com.edudrive.pedagogy.infrastructure.persistence.repository.GpsConsentJpaRepository;
import com.edudrive.pedagogy.web.PedagogyAccess;
import com.edudrive.pedagogy.web.dto.PedagogyDtos.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.*;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pedagogy/lessons/{lessonId}")
public class LessonSessionController {
    private final LessonSessionService sessions;
    private final LessonReadPort lessons;
    private final GpsConsentJpaRepository consents;
    private final PedagogyAccess access;
    private final Clock clock;

    public LessonSessionController(LessonSessionService sessions, LessonReadPort lessons,
            GpsConsentJpaRepository consents, PedagogyAccess access, Clock clock) {
        this.sessions = sessions;
        this.lessons = lessons;
        this.consents = consents;
        this.access = access;
        this.clock = clock;
    }

    @PostMapping("/qr")
    public Map<String, String> qr(@PathVariable UUID lessonId, Principal p) {
        var user = access.require(p, STUDENT);
        return Map.of("token", sessions.generateQr(lessonId, user.id()));
    }

    @PutMapping("/gps-consent")
    public void consent(@PathVariable UUID lessonId, @RequestBody ConsentRequest r, Principal p) {
        var user = access.require(p, STUDENT);
        if (!lessons.lessonBelongsToStudent(lessonId, user.id()))
            throw new PedagogyException(PedagogyException.Type.FORBIDDEN, "Leçon non autorisée");
        GpsConsentEntity e = new GpsConsentEntity();
        e.lessonId = lessonId;
        e.granted = r.granted();
        consents.save(e);
    }

    @PostMapping("/start")
    public void start(@PathVariable UUID lessonId, @Valid @RequestBody SessionRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        sessions.start(lessonId, user.id(), r.studentId(), r.qrToken(), at(r.at()));
    }

    @PostMapping("/stop")
    public void stop(@PathVariable UUID lessonId, @Valid @RequestBody SessionRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        sessions.stop(lessonId, user.id(), r.studentId(), at(r.at()));
    }

    @PostMapping("/absent")
    public void absent(@PathVariable UUID lessonId, @Valid @RequestBody SessionRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        sessions.markAbsent(lessonId, user.id(), r.studentId(), at(r.at()));
    }

    @PostMapping("/track")
    public void track(@PathVariable UUID lessonId, @Valid @RequestBody TrackRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        sessions.recordTrack(lessonId, user.id(), r.studentId(), r.points().stream()
                .map(x -> new TrackPoint(x.latitude(), x.longitude(), x.recordedAt())).toList());
    }

    @GetMapping("/replay")
    public LessonSessionService.Replay replay(@PathVariable UUID lessonId,
            @RequestParam UUID studentId, Principal p) {
        access.readStudent(p, studentId);
        return sessions.replay(lessonId, studentId);
    }

    // l'heure du mobile sert au hors-ligne, mais jamais dans le futur
    private Instant at(Instant requested) {
        Instant now = clock.instant();
        if (requested == null) return now;
        if (requested.isAfter(now.plusSeconds(120)))
            throw new PedagogyException(PedagogyException.Type.INVALID, "Horodatage dans le futur");
        return requested;
    }
}