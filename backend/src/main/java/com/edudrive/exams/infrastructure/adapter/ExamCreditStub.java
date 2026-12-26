// exams/infrastructure/adapter/ExamCreditStub.java : TEMPORAIRE
package com.edudrive.exams.infrastructure.adapter;
import com.edudrive.exams.domain.port.ExamCreditPort;
import java.util.UUID;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("stub")
public class ExamCreditStub implements ExamCreditPort {
    public boolean canStartMockExam(UUID studentId, long alreadyTaken) { return true; }
}