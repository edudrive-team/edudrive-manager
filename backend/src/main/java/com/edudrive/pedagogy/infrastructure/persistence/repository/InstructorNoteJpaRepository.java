package com.edudrive.pedagogy.infrastructure.persistence.repository;

import com.edudrive.pedagogy.infrastructure.persistence.entity.*;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.Instant;
import java.util.*;

public interface InstructorNoteJpaRepository extends JpaRepository<InstructorNoteEntity, Long> {

    List<InstructorNoteEntity> findByStudentIdOrderByCreatedAtDesc(UUID studentId);
}