// pedagogy/web/controller/PedagogyController.java
package com.edudrive.pedagogy.web.controller;

import static com.edudrive.users.domain.model.UserRole.*;

import com.edudrive.pedagogy.application.service.*;
import com.edudrive.pedagogy.domain.model.*;
import com.edudrive.pedagogy.domain.port.*;
import com.edudrive.pedagogy.infrastructure.persistence.entity.InstructorNoteEntity;
import com.edudrive.pedagogy.infrastructure.persistence.repository.InstructorNoteJpaRepository;
import com.edudrive.pedagogy.web.PedagogyAccess;
import com.edudrive.pedagogy.web.dto.PedagogyDtos.*;
import com.edudrive.security.ApiException;
import jakarta.validation.Valid;
import java.security.Principal;
import java.time.Instant;
import java.util.*;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/pedagogy")
public class PedagogyController {
    public record NoteView(Long id, UUID instructorId, String content, Instant createdAt) { }
    public record Badges(StudentStats stats, int level, List<String> badges) { }

    private final AssessmentService assessmentService;
    private final ProgressService progress;
    private final BadgeService badges;
    private final LearningBookService book;
    private final AssessmentRepositoryPort assessments;
    private final CompetencyRepositoryPort competencies;
    private final SignaturePort signatures;
    private final InstructorNoteJpaRepository notes;
    private final PedagogyAccess access;

    public PedagogyController(AssessmentService assessmentService, ProgressService progress,
            BadgeService badges, LearningBookService book, AssessmentRepositoryPort assessments,
            CompetencyRepositoryPort competencies, SignaturePort signatures,
            InstructorNoteJpaRepository notes, PedagogyAccess access) {
        this.assessmentService = assessmentService;
        this.progress = progress;
        this.badges = badges;
        this.book = book;
        this.assessments = assessments;
        this.competencies = competencies;
        this.signatures = signatures;
        this.notes = notes;
        this.access = access;
    }

    @PostMapping("/assessments")
    @ResponseStatus(HttpStatus.CREATED)
    public Assessment submit(@Valid @RequestBody AssessmentRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        return assessmentService.submit(r.lessonId(), r.studentId(), user.id(), r.comment(),
                r.items().stream().map(i -> i.toItem()).toList());
    }

    @GetMapping("/students/{id}/assessments")
    public List<Assessment> history(@PathVariable UUID id, Principal p) {
        access.readStudent(p, id);
        return assessments.findByStudentIdOrderByCreatedAt(id);
    }

    @GetMapping("/students/{id}/progress")
    public ProgressSummary progress(@PathVariable UUID id, Principal p) {
        access.readStudent(p, id);
        return progress.summary(id);
    }

    @GetMapping("/students/{id}/badges")
    public Badges badges(@PathVariable UUID id, Principal p) {
        access.readStudent(p, id);
        StudentStats s = badges.stats(id);
        return new Badges(s, 1 + (int) (s.hoursDone() / 10), badges.earnedBadges(id));
    }

    @GetMapping("/students/{id}/book.pdf")
    public ResponseEntity<byte[]> book(@PathVariable UUID id, Principal p) {
        access.readStudent(p, id);
        return pdf(book.generate(id), "livret.pdf");
    }

    @GetMapping("/assessments/{id}/report.pdf")
    public ResponseEntity<byte[]> report(@PathVariable Long id, Principal p) {
        Assessment a = find(id);
        access.readStudent(p, a.studentId());
        return pdf(book.sessionReport(a), "seance.pdf");
    }

    @PutMapping("/assessments/{id}/signature")
    public void sign(@PathVariable Long id, @Valid @RequestBody SignatureRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        if (!find(id).instructorId().equals(user.id()))
            throw new PedagogyException(PedagogyException.Type.FORBIDDEN, "Séance non autorisée");
        signatures.save(id, Base64.getDecoder().decode(r.pngBase64()));
    }

    @GetMapping("/competencies")
    public List<Competency> referential(Principal p) {
        access.require(p);
        return competencies.findAll();
    }

    @PostMapping("/competencies")
    public Competency addCompetency(@Valid @RequestBody CompetencyRequest r, Principal p) {
        access.require(p, ADMIN);
        return competencies.save(new Competency(null, r.code(), r.label(), r.domainCode(), r.domainLabel()));
    }

    @PutMapping("/competencies/{id}")
    public Competency editCompetency(@PathVariable Long id, @Valid @RequestBody CompetencyRequest r, Principal p) {
        access.require(p, ADMIN);
        return competencies.save(new Competency(id, r.code(), r.label(), r.domainCode(), r.domainLabel()));
    }

    // Notes privées : visibles uniquement par leur auteur et l'administrateur
    @PostMapping("/students/{id}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public void addNote(@PathVariable UUID id, @Valid @RequestBody NoteRequest r, Principal p) {
        var user = access.require(p, INSTRUCTOR);
        access.readStudent(p, id);
        InstructorNoteEntity e = new InstructorNoteEntity();
        e.studentId = id;
        e.instructorId = user.id();
        e.content = r.content();
        e.createdAt = Instant.now();
        notes.save(e);
    }

    @GetMapping("/students/{id}/notes")
    public List<NoteView> notes(@PathVariable UUID id, Principal p) {
        var user = access.require(p, INSTRUCTOR, ADMIN);
        return notes.findByStudentIdOrderByCreatedAtDesc(id).stream()
                .filter(n -> user.role() == ADMIN || n.instructorId.equals(user.id()))
                .map(n -> new NoteView(n.id, n.instructorId, n.content, n.createdAt))
                .toList();
    }

    private Assessment find(Long id) {
        return assessments.findById(id).orElseThrow(() -> new ApiException(
                ApiException.Kind.NOT_FOUND, "NOT_FOUND", "Évaluation introuvable."));
    }

    private static ResponseEntity<byte[]> pdf(byte[] body, String name) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + name)
                .body(body);
    }
}