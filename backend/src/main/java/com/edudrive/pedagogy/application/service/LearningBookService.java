package com.edudrive.pedagogy.application.service;

import com.edudrive.pedagogy.domain.port.AssessmentRepositoryPort;
import com.edudrive.pedagogy.domain.port.PdfGeneratorPort;
import com.edudrive.pedagogy.domain.port.StudentAccessPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class LearningBookService {

    private final AssessmentRepositoryPort assessments;
    private final StudentAccessPort students;
    private final PdfGeneratorPort pdf;

    public LearningBookService(AssessmentRepositoryPort assessments,
                               StudentAccessPort students,
                               PdfGeneratorPort pdf) {
        this.assessments = assessments;
        this.students = students;
        this.pdf = pdf;
    }

    public byte[] generate(Long studentId) {
        return pdf.learningBook(students.fullName(studentId),
                assessments.findByStudentIdOrderByCreatedAt(studentId));
    }
}