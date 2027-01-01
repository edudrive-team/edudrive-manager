package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.LicenseCategory;
import com.edudrive.administration.domain.port.LicenseCategories;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class JdbcLicenseCategories implements LicenseCategories {
  private static final String ALL = "select code, label, active from license_categories order by code";

  private final JdbcTemplate jdbc;

  public JdbcLicenseCategories(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public List<LicenseCategory> all() {
    return read(ALL);
  }

  @Override
  public List<LicenseCategory> allForUpdate() {
    return read(ALL + " for update");
  }

  private List<LicenseCategory> read(String sql) {
    return jdbc.query(
        sql,
        (rs, i) ->
            new LicenseCategory(rs.getString("code"), rs.getString("label"), rs.getBoolean("active")));
  }

  @Override
  public void setActive(String code, boolean active) {
    jdbc.update("update license_categories set active = ? where code = ?", active, code);
  }
}
