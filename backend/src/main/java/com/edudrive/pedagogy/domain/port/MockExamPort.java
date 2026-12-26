package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

public interface MockExamPort {
    boolean hasPerfectMockExam(UUID studentId);
}