// repository/DrivingExamJpaRepository.java
package com.edudrive.exams.infrastructure.persistence.repository;
import com.edudrive.exams.infrastructure.persistence.entity.DrivingExamEntity;
import java.util.*;
import org.springframework.data.jpa.repository.JpaRepository;
public interface DrivingExamJpaRepository extends JpaRepository<DrivingExamEntity, Long> {
    List<DrivingExamEntity> findByStudentIdOrderByTakenOnDesc(UUID studentId);
}