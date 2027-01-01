package com.edudrive.dashboard;

import com.edudrive.dashboard.application.service.PedagogicalDashboardService;
import com.edudrive.pedagogy.domain.model.ProgressSummary;
import com.edudrive.pedagogy.domain.port.ProgressQuery;
import com.edudrive.exams.application.service.MockExamService;
import com.edudrive.users.domain.model.*;
import com.edudrive.users.domain.port.AccountDirectory;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class M4PedagogicalDashboardTest {
    @Test void averagesOnlyEvaluatedStudentsAndRanksWeakCompetencies() {
        var accounts = mock(AccountDirectory.class);
        var progress = mock(ProgressQuery.class);
        var exams = mock(MockExamService.class);
        var student = mock(StudentRecord.class);
        var account = mock(UserAccount.class);
        var id = UUID.randomUUID();
        when(student.account()).thenReturn(account);
        when(account.id()).thenReturn(id);
        when(accounts.searchStudents(any())).thenReturn(new PageResult<>(List.of(student), 1, 0, 100));
        when(progress.summary(id)).thenReturn(new ProgressSummary(id, 2, 3, Map.of(), List.of("Priorités"), List.of(), 0.75));
        when(exams.history(id)).thenReturn(List.of(new MockExamService.Summary(UUID.randomUUID(), "NORMAL",
            java.time.Instant.now(), 80, true)));
        var result = new PedagogicalDashboardService(accounts, progress, exams).current();
        assertEquals(1, result.evaluatedStudents());
        assertEquals(75.0, result.meanMasteryPercent());
        assertEquals("Priorités", result.weakCompetencies().get(0).label());
        assertEquals(100.0, result.mockPassPercent());
    }
}
