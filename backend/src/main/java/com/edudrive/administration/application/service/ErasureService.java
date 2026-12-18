package com.edudrive.administration.application.service;

import com.edudrive.administration.domain.model.AuditEntry;
import com.edudrive.administration.domain.model.ErasureRequest;
import com.edudrive.administration.domain.port.AuditTrail;
import com.edudrive.administration.domain.port.ErasureRequests;
import com.edudrive.administration.domain.port.PersonalDataContributor;
import com.edudrive.security.ApiException;
import com.edudrive.users.domain.model.UserAccount;
import com.edudrive.users.domain.model.UserRole;
import com.edudrive.users.domain.port.UserAccounts;
import java.time.Clock;
import java.util.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Droit à l'effacement (cahier §3.5.9) : l'élève demande, l'admin valide ou refuse. Valider
 * anonymise le compte dans TOUS les domaines, dans une seule transaction (tout ou rien) ; les
 * fichiers sont supprimés après le commit. Le personnel n'est pas concerné : on le désactive.
 */
@Service
@Transactional
public class ErasureService {
  private static final Logger log = LoggerFactory.getLogger(ErasureService.class);
  private static final String MODULE = "ADMINISTRATION";

  /** Détail pour l'admin : la demande et, si elle est ouverte, ce qui empêche de l'exécuter. */
  public record Review(ErasureRequests.Listed request, Map<String, List<String>> blockers) {}

  public record Page(List<ErasureRequests.Listed> items, long total, int page, int size) {}

  private final ErasureRequests requests;
  private final UserAccounts users;
  private final List<PersonalDataContributor> contributors;
  private final FileIntake files;
  private final AuditTrail trail;
  private final Clock clock;

  public ErasureService(
      ErasureRequests requests,
      UserAccounts users,
      List<PersonalDataContributor> contributors,
      FileIntake files,
      AuditTrail trail,
      Clock clock) {
    this.requests = requests;
    this.users = users;
    this.contributors =
        contributors.stream().sorted(Comparator.comparing(PersonalDataContributor::domain)).toList();
    this.files = files;
    this.trail = trail;
    this.clock = clock;
  }

  // ---- Élève ----

  public ErasureRequest request(UUID me, String reason) {
    UserAccount user = users.findForUpdate(me).orElseThrow(ErasureService::notFound);
    if (user.role() != UserRole.STUDENT)
      throw new ApiException(ApiException.Kind.FORBIDDEN, "ERASURE_STUDENTS_ONLY",
          "Réservé aux élèves : le compte du personnel se désactive par l'administration.");
    var request = ErasureRequest.open(me, blankToNull(reason), clock.instant());
    if (!requests.create(request)) throw alreadyRequested();
    trace(me, "ERASURE_REQUESTED", "USER", me, Map.of("requestId", request.id().toString()));
    return request;
  }

  @Transactional(readOnly = true)
  public ErasureRequest mine(UUID me) {
    return requests.latestOf(me).orElseThrow(() ->
        new ApiException(ApiException.Kind.NOT_FOUND, "NO_ERASURE_REQUEST", "Aucune demande d'effacement."));
  }

  public void cancel(UUID me) {
    var open = requests.openForUpdate(me).orElseThrow(() ->
        new ApiException(ApiException.Kind.NOT_FOUND, "NO_OPEN_ERASURE_REQUEST", "Aucune demande en cours."));
    saveOrStale(open.cancelled(clock.instant()));
    trace(me, "ERASURE_CANCELLED", "USER", me, Map.of("requestId", open.id().toString()));
  }

  // ---- Administrateur ----

  @Transactional(readOnly = true)
  public Page list(ErasureRequest.Status status, int page, int size) {
    return new Page(requests.list(status, size, page * size), requests.count(status), page, size);
  }

  @Transactional(readOnly = true)
  public Review review(UUID id) {
    var listed = requests.find(id).orElseThrow(ErasureService::notFound);
    return new Review(listed, listed.request().isOpen() ? blockers(listed.request().userId()) : Map.of());
  }

  public ErasureRequest reject(UUID admin, UUID id, long expectedVersion, String reason) {
    var open = lockOpen(id, expectedVersion);
    var rejected = open.rejected(admin, reason.strip(), clock.instant());
    saveOrStale(rejected);
    trace(admin, "ERASURE_REJECTED", "ERASURE_REQUEST", id,
        Map.of("userId", open.userId().toString(), "reason", rejected.decisionReason()));
    return rejected;
  }

  /** Valide et exécute : anonymisation dans tous les domaines, puis suppression des fichiers. */
  public ErasureRequest approve(UUID admin, UUID id, long expectedVersion) {
    var open = lockOpen(id, expectedVersion);
    UUID userId = open.userId();
    UserAccount user = users.findForUpdate(userId).orElseThrow(ErasureService::notFound);
    if (user.role() != UserRole.STUDENT)
      throw new ApiException(ApiException.Kind.CONFLICT, "ERASURE_STUDENTS_ONLY", "Seul un compte élève s'efface.");

    var blockers = blockers(userId);
    if (!blockers.isEmpty())
      throw new ApiException(ApiException.Kind.CONFLICT, "ERASURE_BLOCKED",
          "Effacement impossible pour l'instant : " + String.join(" ; ", blockers.values().stream().flatMap(List::stream).toList()));

    trace(admin, "ERASURE_APPROVED", "ERASURE_REQUEST", id, Map.of("userId", userId.toString()));
    // Fichiers relevés AVANT l'effacement : ensuite, plus aucune ligne ne les désigne.
    var keys = new ArrayList<String>();
    for (var c : contributors) {
      try {
        c.files(userId).forEach(f -> keys.add(f.storageKey()));
        c.erase(userId, id);
      } catch (RuntimeException e) {
        log.error("Effacement {} impossible pour {}", c.domain(), userId, e);
        throw new ApiException(ApiException.Kind.UNAVAILABLE, "ERASURE_FAILED",
            "Effacement annulé (" + c.domain() + ") : rien n'a été modifié, réessayez plus tard.");
      }
    }
    keys.forEach(files::discardAfterCommit); // seulement si tout est validé

    var done = open.completed(admin, clock.instant());
    saveOrStale(done);
    trace(admin, "ERASURE_COMPLETED", "ERASURE_REQUEST", id, Map.of(
        "userId", userId.toString(),
        "domains", contributors.stream().map(PersonalDataContributor::domain).toList(),
        "files", keys.size()));
    return done;
  }

  private Map<String, List<String>> blockers(UUID userId) {
    var out = new LinkedHashMap<String, List<String>>();
    for (var c : contributors) {
      var reasons = c.erasureBlockers(userId);
      if (!reasons.isEmpty()) out.put(c.domain(), List.copyOf(reasons));
    }
    return out;
  }

  private ErasureRequest lockOpen(UUID id, long expectedVersion) {
    var request = requests.findForUpdate(id).orElseThrow(ErasureService::notFound);
    if (!request.isOpen())
      throw new ApiException(ApiException.Kind.CONFLICT, "ERASURE_ALREADY_DECIDED", "Demande déjà traitée.");
    if (request.version() != expectedVersion) throw stale();
    return request;
  }

  private void saveOrStale(ErasureRequest r) {
    if (!requests.save(r)) throw stale();
  }

  private void trace(UUID actor, String action, String type, UUID entity, Map<String, Object> values) {
    trail.record(new AuditEntry(actor, MODULE, action, type, entity.toString(), null, values));
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.strip();
  }

  private static ApiException notFound() {
    return new ApiException(ApiException.Kind.NOT_FOUND, "ERASURE_REQUEST_NOT_FOUND", "Demande introuvable.");
  }

  private static ApiException alreadyRequested() {
    return new ApiException(ApiException.Kind.CONFLICT, "ERASURE_ALREADY_REQUESTED", "Une demande est déjà en cours.");
  }

  private static ApiException stale() {
    return new ApiException(ApiException.Kind.CONFLICT, "STALE_VERSION", "La demande a changé : rechargez-la.");
  }
}
