package com.edudrive.pedagogy.application.service;

import java.util.UUID;

import com.edudrive.pedagogy.application.service.PedagogyException.Type;
import com.edudrive.pedagogy.domain.model.GeoMath;
import com.edudrive.pedagogy.domain.model.TrackPoint;
import com.edudrive.pedagogy.domain.port.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
@Transactional
public class LessonSessionService {

    public record Replay(List<TrackPoint> points, double distanceKm) { }

    private final LessonReadPort lessons;
    private final LessonLifecyclePort lifecycle;
    private final QrTokenPort qrTokens;
    private final ConsentPort consents;
    private final TrackRepositoryPort tracks;

    public LessonSessionService(LessonReadPort lessons, LessonLifecyclePort lifecycle,
                                QrTokenPort qrTokens, ConsentPort consents,
                                TrackRepositoryPort tracks) {
        this.lessons = lessons;
        this.lifecycle = lifecycle;
        this.qrTokens = qrTokens;
        this.consents = consents;
        this.tracks = tracks;
    }

    public String generateQr(UUID lessonId, UUID studentId) {
        checkStudent(lessonId, studentId);
        return qrTokens.create(lessonId, studentId);
    }

    public void start(UUID lessonId, UUID instructorId, UUID studentId,
                      String qrToken, Instant at) {
        checkInstructor(lessonId, instructorId, studentId);
        if (!qrTokens.isValid(qrToken, lessonId, studentId, at)) {
            throw new PedagogyException(Type.INVALID, "QR code invalide ou expiré");
        }
        lifecycle.start(lessonId, instructorId, at);
    }

    public void stop(UUID lessonId, UUID instructorId, UUID studentId, Instant at) {
        checkInstructor(lessonId, instructorId, studentId);
        lifecycle.stop(lessonId, instructorId, at);
    }

    public void markAbsent(UUID lessonId, UUID instructorId, UUID studentId, Instant at) {
        checkInstructor(lessonId, instructorId, studentId);
        lifecycle.markAbsent(lessonId, instructorId, at);
    }

    public void recordTrack(UUID lessonId, UUID instructorId, UUID studentId,
                            List<TrackPoint> points) {
        checkInstructor(lessonId, instructorId, studentId);
        if (!consents.hasGpsConsent(lessonId)) {
            throw new PedagogyException(Type.FORBIDDEN, "Pas de consentement GPS");
        }
                if (points == null || points.isEmpty()) {
            throw new PedagogyException(Type.INVALID, "Aucun point GPS");
        }
        tracks.saveAll(lessonId, points);
    }

    @Transactional(readOnly = true)
    public Replay replay(UUID lessonId, UUID studentId) {
        checkStudent(lessonId, studentId);
        List<TrackPoint> points = tracks.findByLessonId(lessonId);
        return new Replay(points, GeoMath.totalKm(points));
    }

    private void checkInstructor(UUID lessonId, UUID instructorId, UUID studentId) {
        if (!lessons.lessonBelongsTo(lessonId, instructorId, studentId)) {
            throw new PedagogyException(Type.FORBIDDEN, "Leçon non autorisée");
        }
    }

    private void checkStudent(UUID lessonId, UUID studentId) {
        if (!lessons.lessonBelongsToStudent(lessonId, studentId)) {
            throw new PedagogyException(Type.FORBIDDEN, "Leçon non autorisée");
        }
    }
}