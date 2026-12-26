package com.edudrive.pedagogy.domain.port;

import java.util.UUID;

public interface StudentAccessPort {
    boolean isActiveStudent(UUID studentId);       // fourni par M1
    String fullName(UUID studentId);
}