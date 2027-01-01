package com.edudrive.administration.infrastructure.persistence.repository;

import com.edudrive.administration.domain.model.ReminderCase;
import com.edudrive.administration.domain.model.ReminderKind;
import com.edudrive.administration.domain.model.ReminderNeed;
import com.edudrive.administration.domain.port.ReminderLog;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Transactional(propagation = Propagation.MANDATORY)
public class JdbcReminderLog implements ReminderLog {
  private record OpenCase(UUID id, UUID studentId, String kind) {}

  private final JdbcTemplate jdbc;

  public JdbcReminderLog(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  @Transactional(readOnly = true)
  public Set<UUID> activeStudents() {
    return new HashSet<>(
        jdbc.queryForList(
            "select u.id from users u join student_profiles p on p.user_id = u.id"
                + " where u.role = 'STUDENT' and u.status = 'ACTIVE' and p.status = 'ACTIVE'",
            UUID.class));
  }

  @Override
  public ReminderCase open(ReminderNeed n, LocalDate today) {
    jdbc.update(
        "update student_reminder_cases set closed_on = ?"
            + " where student_id = ? and kind = ? and closed_on is null and subject <> ?",
        today, n.studentId(), n.kind().name(), n.subject());
    jdbc.update(
        "insert into student_reminder_cases (id, student_id, kind, subject, opened_on) values (?, ?, ?, ?, ?)"
            + " on conflict (student_id, kind) where closed_on is null do nothing",
        UUID.randomUUID(), n.studentId(), n.kind().name(), n.subject(), today);
    // Verrou d'abord, dernière étape ensuite : elle tient compte d'un autre serveur tout juste fini.
    var opened =
        jdbc.queryForObject(
            "select id, opened_on from student_reminder_cases"
                + " where student_id = ? and kind = ? and closed_on is null for update",
            (rs, i) ->
                new ReminderCase(rs.getObject("id", UUID.class), rs.getObject("opened_on", LocalDate.class), null),
            n.studentId(), n.kind().name());
    Integer last =
        jdbc.queryForObject(
            "select max(step) from student_reminders where case_id = ?", Integer.class, opened.id());
    return new ReminderCase(opened.id(), opened.openedOn(), last);
  }

  @Override
  public boolean record(UUID caseId, int step, ReminderCase.Channel channel) {
    return jdbc.update(
            "insert into student_reminders (case_id, step, channel) values (?, ?, ?) on conflict do nothing",
            caseId, step, channel.name())
        == 1;
  }

  @Override
  public void closeResolved(Set<ReminderKind> kinds, List<ReminderNeed> needs, LocalDate today) {
    Set<String> stillNeeded =
        needs.stream().map(n -> n.studentId() + ":" + n.kind()).collect(Collectors.toSet());
    Set<String> names = kinds.stream().map(Enum::name).collect(Collectors.toSet());
    jdbc.query(
            "select id, student_id, kind from student_reminder_cases where closed_on is null",
            (rs, i) ->
                new OpenCase(
                    rs.getObject("id", UUID.class), rs.getObject("student_id", UUID.class), rs.getString("kind")))
        .stream()
        .filter(c -> names.contains(c.kind()) && !stillNeeded.contains(c.studentId() + ":" + c.kind()))
        .forEach(
            c ->
                jdbc.update(
                    "update student_reminder_cases set closed_on = ? where id = ? and closed_on is null",
                    today, c.id()));
  }
}
