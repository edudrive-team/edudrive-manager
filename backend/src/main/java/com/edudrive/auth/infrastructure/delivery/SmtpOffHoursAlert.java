package com.edudrive.auth.infrastructure.delivery;

import com.edudrive.auth.domain.port.OffHoursAlert;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.model.UserStatus;
import com.edudrive.users.domain.port.AccountDirectory;

/** Un email à chaque administrateur actif qui a une adresse. */
class SmtpOffHoursAlert implements OffHoursAlert {
  private static final int MAX_ADMINS = 50;

  private final SchoolMailer mailer;
  private final MailTemplates templates;
  private final AccountDirectory accounts;

  SmtpOffHoursAlert(SchoolMailer mailer, MailTemplates templates, AccountDirectory accounts) {
    this.mailer = mailer;
    this.templates = templates;
    this.accounts = accounts;
  }

  @Override
  public void raise(Login login) {
    mailer.later(
        "OFF_HOURS",
        () ->
            accounts.searchStaff(UserRole.ADMIN, null, 0, MAX_ADMINS).items().stream()
                .map(staff -> staff.account())
                .filter(a -> a.status() == UserStatus.ACTIVE && a.email() != null)
                // Un envoi par tâche : une adresse refusée n'empêche pas les autres.
                .forEach(
                    a ->
                        mailer.later(
                            "OFF_HOURS",
                            () -> mailer.send(a.email(), school -> templates.offHours(login, school)))));
  }
}
