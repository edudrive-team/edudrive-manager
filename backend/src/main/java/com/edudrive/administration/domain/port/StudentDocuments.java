package com.edudrive.administration.domain.port;

import com.edudrive.administration.domain.model.StudentDocument;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface StudentDocuments {
  List<StudentDocument> ofStudent(UUID studentId);

  List<StudentDocument> ofStudents(Collection<UUID> studentIds);

  long countOfStudent(UUID studentId);

  Optional<StudentDocument> find(UUID id);

  void create(StudentDocument document);

  /** Écrit la relecture si la version est encore expectedVersion ; sinon false. */
  boolean review(StudentDocument document, long expectedVersion);

  void delete(UUID id);
}
