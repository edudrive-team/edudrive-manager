package com.edudrive.users.infrastructure.privacy;

import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.edudrive.administration.infrastructure.privacy.JdbcRows;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** M1 : compte, profil élève, catégories enseignées, comptes liés, sessions et photo. Jamais de secret. */
@Component
public class AccountDataContributor implements PersonalDataContributor {
  private final JdbcTemplate jdbc;

  public AccountDataContributor(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public String domain() {
    return "ACCOUNT";
  }

  @Override
  public Map<String, Object> export(UUID userId) {
    var out = new LinkedHashMap<String, Object>();
    var account =
        jdbc.queryForList(
            "select id, email, phone, first_name, last_name, role, status, created_at, updated_at,"
                + " (photo_key is not null) as has_photo, totp_enabled"
                + " from users where id = ?",
            userId);
    if (account.isEmpty()) return Map.of();
    out.put("account", JdbcRows.clean(account.get(0)));

    var changes =
        jdbc.queryForList(
            "select type, new_value, requested_at from contact_changes where user_id = ? order by 1",
            userId);
    if (!changes.isEmpty()) out.put("pendingContacts", JdbcRows.clean(changes));

    var profile =
        jdbc.queryForList(
            "select p.license_category, p.registration_date, p.status,"
                + " r.first_name as referent_first_name, r.last_name as referent_last_name"
                + " from student_profiles p left join users r on r.id = p.referent_instructor_id"
                + " where p.user_id = ?",
            userId);
    if (!profile.isEmpty()) out.put("studentProfile", JdbcRows.clean(profile.get(0)));

    var categories =
        jdbc.queryForList(
            "select license_category from instructor_categories where instructor_id = ? order by 1",
            String.class, userId);
    if (!categories.isEmpty()) out.put("teachingCategories", categories);

    var linked =
        jdbc.queryForList(
            "select provider, subject, created_at from oauth_identities where user_id = ? order by 1",
            userId);
    if (!linked.isEmpty()) out.put("linkedAccounts", JdbcRows.clean(linked));

    out.put(
        "sessions",
        JdbcRows.clean(
            jdbc.queryForList(
                "select created_at, expires_at, revoked_at from refresh_tokens"
                    + " where user_id = ? order by created_at",
                userId)));
    return out;
  }

  /**
   * Anonymisation : la ligne users reste (le registre des heures et le journal la référencent),
   * mais plus rien ne permet de retrouver la personne ni de se connecter.
   */
  @Override
  public void erase(UUID userId, UUID requestId) {
    jdbc.update(
        "update users set email = ?, phone = null, first_name = 'Élève', last_name = 'anonymisé',"
            + " password_hash = '!', status = 'DISABLED', failed_login_attempts = 0, locked_until = null,"
            + " totp_secret = null, totp_enabled = false, totp_last_step = null,"
            + " photo_key = null, photo_content_type = null, photo_updated_at = null,"
            + " updated_at = now(), version = version + 1"
            + " where id = ?",
        "anonyme-" + userId + "@invalid", userId);
    jdbc.update(
        "update student_profiles set referent_instructor_id = null, status = 'ARCHIVED' where user_id = ?",
        userId);
    for (String table : List.of("refresh_tokens", "one_time_codes", "mfa_challenges", "totp_recovery_codes",
        "oauth_identities", "contact_changes"))
      jdbc.update("delete from " + table + " where user_id = ?", userId);
  }

  @Override
  public List<PersonalFile> files(UUID userId) {
    return jdbc.query(
        "select photo_key, photo_content_type from users where id = ? and photo_key is not null",
        (rs, i) ->
            new PersonalFile(
                "photo-profil" + ("image/png".equals(rs.getString(2)) ? ".png" : ".jpg"), rs.getString(1)),
        userId);
  }
}
