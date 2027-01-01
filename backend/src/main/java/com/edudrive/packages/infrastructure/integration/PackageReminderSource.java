package com.edudrive.packages.infrastructure.integration;

import com.edudrive.administration.domain.model.ReminderKind;
import com.edudrive.administration.domain.model.ReminderNeed;
import com.edudrive.administration.domain.model.SchoolSettings;
import com.edudrive.administration.domain.port.ReminderSource;
import com.edudrive.packages.domain.model.PackageAlert;
import com.edudrive.packages.domain.port.StudentPackages;
import com.edudrive.packages.domain.port.StudentPackages.Overview;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Forfaits à relancer (§3.1.5) : mêmes alertes et mêmes seuils que l'écran du secrétariat. */
@Component
public class PackageReminderSource implements ReminderSource {
  private static final int PAGE = 200;
  private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
  private static final Map<PackageAlert, ReminderKind> RELAYED =
      Map.of(
          PackageAlert.LOW_BALANCE, ReminderKind.PACKAGE_LOW_BALANCE,
          PackageAlert.EXHAUSTED, ReminderKind.PACKAGE_EXHAUSTED,
          PackageAlert.EXPIRING_SOON, ReminderKind.PACKAGE_EXPIRING);

  private final StudentPackages packages;

  public PackageReminderSource(StudentPackages packages) {
    this.packages = packages;
  }

  @Override
  public Set<ReminderKind> kinds() {
    return EnumSet.copyOf(RELAYED.values());
  }

  @Override
  public List<ReminderNeed> needs(LocalDate today, SchoolSettings settings, Set<UUID> activeStudents) {
    var needs = new ArrayList<ReminderNeed>();
    RELAYED.forEach(
        (alert, kind) -> {
          List<Overview> rows;
          int page = 0;
          do {
            rows =
                packages.overview(
                    alert, today, settings.lowBalanceMinutes(), settings.expiringWithinDays(), page++, PAGE);
            rows.forEach(r -> needs.add(need(kind, r)));
          } while (rows.size() == PAGE);
        });
    return needs;
  }

  private static ReminderNeed need(ReminderKind kind, Overview row) {
    String offer = "« " + row.offerName() + " »";
    String left = duration(row.pkg().availableMinutes());
    String title, body;
    switch (kind) {
      case PACKAGE_LOW_BALANCE -> {
        title = "Solde de conduite faible";
        body = "Il vous reste " + left + " de conduite sur votre forfait " + offer
            + ". Contactez le secrétariat pour le compléter.";
      }
      case PACKAGE_EXHAUSTED -> {
        title = "Forfait épuisé";
        body = "Votre forfait " + offer + " n'a plus d'heures disponibles. Contactez le secrétariat pour"
            + " continuer vos leçons.";
      }
      default -> {
        title = "Forfait bientôt expiré";
        body = "Votre forfait " + offer + " expire le " + DATE.format(row.pkg().expiresOn())
            + " : il vous reste " + left + " à utiliser.";
      }
    }
    return new ReminderNeed(row.studentId(), kind, row.pkg().id().toString(), title, body);
  }

  static String duration(int minutes) {
    int hours = minutes / 60, rest = minutes % 60;
    if (hours == 0) return rest + " min";
    return rest == 0 ? hours + " h" : hours + " h " + String.format("%02d", rest);
  }
}
