package com.edudrive.pedagogy.domain.port;

public interface StudentAccessPort {
    boolean isActiveStudent(Long studentId);       // fourni par M1
    String fullName(Long studentId);
}