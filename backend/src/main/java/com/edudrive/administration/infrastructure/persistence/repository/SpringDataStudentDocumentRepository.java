package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.infrastructure.persistence.entity.StudentDocumentEntity;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataStudentDocumentRepository extends JpaRepository<StudentDocumentEntity, UUID> {
  @Query("select d from StudentDocumentEntity d where d.studentId = :studentId")
  List<StudentDocumentEntity> ofStudent(UUID studentId);

  @Query("select d from StudentDocumentEntity d where d.studentId in :studentIds")
  List<StudentDocumentEntity> ofStudents(Collection<UUID> studentIds);

  @Query("select count(d) from StudentDocumentEntity d where d.studentId = :studentId")
  long countOfStudent(UUID studentId);

  @Lock(LockModeType.PESSIMISTIC_WRITE)
  @Query("select d from StudentDocumentEntity d where d.id = :id")
  Optional<StudentDocumentEntity> lock(UUID id);
}
