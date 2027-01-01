package com.edudrive.administration.infrastructure.privacy;

import com.edudrive.administration.domain.port.PersonalDataContributor;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** M1 : pièces justificatives (métadonnées et fichiers) et relances envoyées à l'élève. */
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
    var reminders =
        jdbc.queryForList(
            "select c.kind, c.opened_on, c.closed_on, r.step + 1 as step, r.channel, r.sent_at"
                + " from student_reminder_cases c join student_reminders r on r.case_id = c.id"
                + " where c.student_id = ? order by r.sent_at",
            userId);
    var out = new LinkedHashMap<String, Object>();
    if (!docs.isEmpty()) out.put("documents", JdbcRows.clean(docs));
    if (!reminders.isEmpty()) out.put("reminders", JdbcRows.clean(reminders));
    return out;
  }

  /** Pièces supprimées (lignes ici, fichiers par M1 après le commit). */
  @Override
  public void erase(UUID userId, UUID requestId) {
    jdbc.update("delete from student_documents where student_id = ?", userId);
    jdbc.update("delete from student_reminder_cases where student_id = ?", userId);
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
