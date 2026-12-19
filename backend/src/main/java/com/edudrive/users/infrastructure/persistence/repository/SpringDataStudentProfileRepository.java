package com.edudrive.users.infrastructure.persistence.repository;

import com.edudrive.users.infrastructure.persistence.entity.StudentProfileEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SpringDataStudentProfileRepository
    extends JpaRepository<StudentProfileEntity, UUID> {
  @Query(
      value = "select exists (select 1 from license_categories where code = :code and active)",
      nativeQuery = true)
  boolean isCategoryOffered(String code);
}
