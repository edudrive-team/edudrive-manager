package com.edudrive.booking.infrastructure.persistence;

import com.edudrive.booking.domain.port.ResourceLocks;
import java.sql.PreparedStatement;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.*;

@Component
public class JdbcResourceLocks implements ResourceLocks {
  private final JdbcTemplate jdbc;

  public JdbcResourceLocks(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Transactional(propagation = Propagation.MANDATORY)
  public void lock(String key) {
    // Verrou transactionnel : même ressource pour les congés, affectations et réservations.
    jdbc.execute(
        (ConnectionCallback<Void>)
            connection -> {
              try (PreparedStatement query =
                  connection.prepareStatement(
                      "select pg_advisory_xact_lock(hashtextextended(?,0))")) {
                query.setString(1, key);
                query.execute();
              }
              return null;
            });
  }
}
