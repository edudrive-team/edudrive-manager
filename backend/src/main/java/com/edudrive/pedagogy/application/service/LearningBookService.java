package com.edudrive.pedagogy.application.service;

import com.edudrive.pedagogy.domain.model.*;
import com.edudrive.pedagogy.domain.port.*;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LearningBookService {
    private final AssessmentRepositoryPort assessments;
    private final CompetencyRepositoryPort competencies;
    private final SignaturePort signatures;
    private final StudentAccessPort students;
    private final PdfGeneratorPort pdf;

    public LearningBookService(AssessmentRepositoryPort assessments, CompetencyRepositoryPort competencies,
                               SignaturePort signatures, StudentAccessPort students, PdfGeneratorPort pdf) {
        this.assessments = assessments;
        this.competencies = competencies;
        this.signatures = signatures;
        this.students = students;
        this.pdf = pdf;
    }

    public byte[] generate(UUID studentId) {
        return pdf.learningBook(students.fullName(studentId),
                assessments.findByStudentIdOrderByCreatedAt(studentId), labels());
    }

    public byte[] sessionReport(Assessment a) {
        return pdf.sessionReport(students.fullName(a.studentId()), a, labels(),
                signatures.find(a.id()).orElse(null));
    }

    private Map<Long, String> labels() {
        return competencies.findAll().stream()
                .collect(Collectors.toMap(Competency::id, Competency::label));
    }
}