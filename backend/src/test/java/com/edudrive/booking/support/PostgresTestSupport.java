package com.edudrive.booking.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;

/** Garde-fou : aucun scénario métier ne doit écrire dans la base de développement. */
public abstract class PostgresTestSupport {
  @Autowired private DataSource testDataSource;

  @BeforeEach
  void requireSeparateTestDatabase() throws Exception {
    try (Connection c = testDataSource.getConnection()) {
      assertThat(c.getCatalog()).as("Base distincte obligatoire").endsWith("_test");
    }
  }
}
