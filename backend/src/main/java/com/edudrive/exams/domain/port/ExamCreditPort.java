// exams/domain/port/ExamCreditPort.java : quota du forfait, fourni par M1
package com.edudrive.exams.domain.port;
import java.util.UUID;
public interface ExamCreditPort {
    boolean canStartMockExam(UUID studentId, long alreadyTaken);
}