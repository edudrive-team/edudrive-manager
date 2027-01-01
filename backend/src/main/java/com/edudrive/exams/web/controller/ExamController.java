
package com.edudrive.exams.web.controller;

import static com.edudrive.users.domain.model.UserRole.*;

import com.edudrive.exams.application.service.*;
import com.edudrive.exams.domain.port.Readiness;
import com.edudrive.exams.infrastructure.persistence.entity.*;
import com.edudrive.exams.infrastructure.persistence.repository.*;
import com.edudrive.pedagogy.web.PedagogyAccess;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;

import java.security.Principal;
import java.time.LocalDate;
import java.util.*;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/exams")
public class ExamController {

    public record Answers(@NotNull Map<Long, Integer> answers) { }

    public record DrivingRequest(
            @NotNull UUID studentId,
            @NotNull LocalDate takenOn,
            boolean passed,
            boolean eliminatoryFault,
            @Size(max = 2000) String observations
    ) { }

    public record DrivingView(
            Long id,
            String kind,
            LocalDate takenOn,
            boolean passed,
            boolean eliminatoryFault,
            String observations
    ) { }

    public record QuestionRequest(
            @NotBlank String theme,
            @Min(1) @Max(3) int difficulty,
            @NotBlank @Size(max = 1000) String statement,
            @Size(max = 500) String imageUrl,
            @NotBlank @Size(max = 1000) String explanation,
            @NotNull @Size(min = 2, max = 6)
            List<@NotBlank @Size(max = 500) String> choices,
            @Min(0) int correctIndex
    ) { }

    public record QuestionAdminView(
            Long id,
            String theme,
            int difficulty,
            String statement,
            String imageUrl,
            String explanation,
            List<String> choices,
            int correctIndex,
            boolean active
    ) { }

    private final MockExamService mocks;
    private final Readiness readiness;
    private final DrivingExamJpaRepository driving;
    private final QuestionJpaRepository questions;
    private final PedagogyAccess access;

    public ExamController(
            MockExamService mocks,
            Readiness readiness,
            DrivingExamJpaRepository driving,
            QuestionJpaRepository questions,
            PedagogyAccess access
    ) {
        this.mocks = mocks;
        this.readiness = readiness;
        this.driving = driving;
        this.questions = questions;
        this.access = access;
    }

    @PostMapping("/mock")
    public MockExamService.Started start(
            @RequestParam(defaultValue = "NORMAL")
            MockExamService.Mode mode,
            Principal p
    ) {
        return mocks.start(access.require(p, STUDENT).id(), mode);
    }

    @PostMapping("/mock/{id}/submit")
    public MockExamService.Graded submit(
            @PathVariable UUID id,
            @Valid @RequestBody Answers body,
            Principal p
    ) {
        return mocks.submit(
                access.require(p, STUDENT).id(),
                id,
                body.answers()
        );
    }

    @GetMapping("/students/{id}/mock")
    public List<MockExamService.Summary> history(
            @PathVariable UUID id,
            Principal p
    ) {
        access.readStudent(p, id);
        return mocks.history(id);
    }

    @GetMapping("/students/{id}/readiness")
    public Readiness.Result readiness(
            @PathVariable UUID id,
            Principal p
    ) {
        access.readStudent(p, id);
        return readiness.of(id);
    }

    // Blanc de conduite : saisi par le moniteur.
    @PostMapping("/driving/mock")
    public void drivingMock(
            @Valid @RequestBody DrivingRequest r,
            Principal p
    ) {
        var user = access.require(p, INSTRUCTOR);
        access.readStudent(p, r.studentId());
        save("MOCK", user.id(), r);
    }

    // Résultat pratique : saisi par le secrétariat ou l'administrateur.
    @PostMapping("/driving/practical")
    public void practical(
            @Valid @RequestBody DrivingRequest r,
            Principal p
    ) {
        save("PRACTICAL", access.require(p, SECRETARY, ADMIN).id(), r);
    }

    @GetMapping("/students/{id}/driving")
    public List<DrivingView> driving(
            @PathVariable UUID id,
            Principal p
    ) {
        access.readStudent(p, id);

        return driving.findByStudentIdOrderByTakenOnDesc(id)
                .stream()
                .map(e -> new DrivingView(
                        e.id,
                        e.kind,
                        e.takenOn,
                        e.passed,
                        e.eliminatoryFault,
                        e.observations
                ))
                .toList();
    }

    // Consultation de la banque de questions : administrateur uniquement.
    @GetMapping("/questions")
    public List<QuestionAdminView> listQuestions(Principal p) {
        access.require(p, ADMIN);

        return questions.findAllByOrderByThemeAscDifficultyAscIdAsc()
                .stream()
                .map(q -> new QuestionAdminView(
                        q.id,
                        q.theme,
                        q.difficulty,
                        q.statement,
                        q.imageUrl,
                        q.explanation,
                        List.copyOf(q.choices),
                        q.correctIndex,
                        q.active
                ))
                .toList();
    }

    // Ajout d'une question : administrateur uniquement.
    @PostMapping("/questions")
    public Long addQuestion(
            @Valid @RequestBody QuestionRequest r,
            Principal p
    ) {
        access.require(p, ADMIN);

        if (r.correctIndex() >= r.choices().size()) {
            throw new IllegalArgumentException(
                    "correctIndex hors limites"
            );
        }

        QuestionEntity q = new QuestionEntity();
        q.theme = r.theme();
        q.difficulty = r.difficulty();
        q.statement = r.statement();
        q.imageUrl = r.imageUrl();
        q.explanation = r.explanation();
        q.choices = new ArrayList<>(r.choices());
        q.correctIndex = r.correctIndex();

        return questions.save(q).id;
    }

    // Désactivation logique d'une question.
    @DeleteMapping("/questions/{id}")
    public void disable(
            @PathVariable Long id,
            Principal p
    ) {
        access.require(p, ADMIN);

        questions.findById(id).ifPresent(q -> {
            q.active = false;
            questions.save(q);
        });
    }

    private void save(
            String kind,
            UUID author,
            DrivingRequest r
    ) {
        DrivingExamEntity e = new DrivingExamEntity();
        e.kind = kind;
        e.authorId = author;
        e.studentId = r.studentId();
        e.takenOn = r.takenOn();
        e.eliminatoryFault = r.eliminatoryFault();
        e.passed = r.passed() && !r.eliminatoryFault();
        e.observations = r.observations();

        driving.save(e);
    }
}
