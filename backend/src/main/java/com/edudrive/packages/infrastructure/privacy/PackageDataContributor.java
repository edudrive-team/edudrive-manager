package com.edudrive.packages.infrastructure.privacy;

import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.edudrive.administration.infrastructure.privacy.JdbcRows;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** M1 : forfaits de l'élève et registre de ses heures (sans l'auteur des mouvements). */
@Component
public class PackageDataContributor implements PersonalDataContributor {
  private final JdbcTemplate jdbc;

  public PackageDataContributor(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String domain() {
    return "PACKAGES";
  }

  @Override
  public Map<String, Object> export(UUID userId) {
    var packages =
        jdbc.queryForList(
            "select p.id, o.name as offer_name, p.status, p.starts_on, p.expires_on, p.total_minutes,"
                + " p.held_minutes, p.consumed_minutes, p.total_mock_exams, p.used_mock_exams"
                + " from student_packages p join package_offers o on o.id = p.offer_id"
                + " where p.student_id = ? order by p.starts_on",
            userId);
    if (packages.isEmpty()) return Map.of();
    var out = new LinkedHashMap<String, Object>();
    out.put("packages", JdbcRows.clean(packages));
    out.put(
        "ledger",
        JdbcRows.clean(
            jdbc.queryForList(
                "select e.student_package_id as package_id, e.entry_type, e.minutes_delta, e.lesson_id,"
                    + " e.reason, e.created_at"
                    + " from package_ledger_entries e join student_packages p on p.id = e.student_package_id"
                    + " where p.student_id = ? order by e.created_at, e.id",
                userId)));
    return out;
  }
}
