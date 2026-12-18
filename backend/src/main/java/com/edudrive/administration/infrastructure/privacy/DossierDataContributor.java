package com.edudrive.administration.infrastructure.privacy;

import com.edudrive.administration.domain.port.PersonalDataContributor;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** M1 : pièces justificatives (métadonnées et fichiers). */
@Component
public class DossierDataContributor implements PersonalDataContributor {
  private final JdbcTemplate jdbc;

  public DossierDataContributor(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String domain() {
    return "DOSSIER";
  }

  @Override
  public Map<String, Object> export(UUID userId) {
    var docs =
        jdbc.queryForList(
            "select id, document_type, status, expires_on, original_name, content_type, size_bytes,"
                + " uploaded_at, reviewed_at, rejection_reason"
                + " from student_documents where student_id = ? order by uploaded_at",
            userId);
    return docs.isEmpty() ? Map.of() : Map.of("documents", JdbcRows.clean(docs));
  }

  /** Pièces supprimées (lignes ici, fichiers par M1 après le commit). */
  @Override
  public void erase(UUID userId, UUID requestId) {
    jdbc.update("delete from student_documents where student_id = ?", userId);
  }

  @Override
  public List<PersonalFile> files(UUID userId) {
    return jdbc.query(
        "select id, document_type, content_type, storage_key from student_documents"
            + " where student_id = ? order by uploaded_at",
        (rs, i) ->
            new PersonalFile(
                rs.getString("document_type") + "-" + rs.getString("id").substring(0, 8)
                    + extension(rs.getString("content_type")),
                rs.getString("storage_key")),
        userId);
  }

  static String extension(String contentType) {
    return switch (contentType) {
      case "application/pdf" -> ".pdf";
      case "image/png" -> ".png";
      default -> ".jpg";
    };
  }
}
