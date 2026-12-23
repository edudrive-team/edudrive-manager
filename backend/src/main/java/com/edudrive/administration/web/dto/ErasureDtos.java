package com.edudrive.administration.web.dto;

import com.edudrive.administration.application.service.ErasureService;
import com.edudrive.administration.domain.model.ErasureRequest;
import com.edudrive.administration.domain.port.ErasureRequests;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class ErasureDtos {
  private ErasureDtos() {}

  public record RequestInput(@Size(max = 500) String reason) {}

  public record ApproveInput(@NotNull Long expectedVersion) {}

  public record RejectInput(@NotNull Long expectedVersion, @NotBlank @Size(max = 500) String reason) {}

  public record RequestView(
      UUID id, UUID userId, String status, String reason, Instant requestedAt, UUID decidedBy,
      Instant decidedAt, String decisionReason, long version) {
    public static RequestView of(ErasureRequest r) {
      return new RequestView(r.id(), r.userId(), r.status().name(), r.reason(), r.requestedAt(),
          r.decidedBy(), r.decidedAt(), r.decisionReason(), r.version());
    }
  }

  public record ListedView(RequestView request, String firstName, String lastName, String contact) {
    public static ListedView of(ErasureRequests.Listed l) {
      return new ListedView(RequestView.of(l.request()), l.firstName(), l.lastName(), l.contact());
    }
  }

  /** blockers : par domaine, ce qui empêche l'effacement (vide : l'admin peut valider). */
  public record ReviewView(ListedView item, Map<String, List<String>> blockers) {
    public static ReviewView of(ErasureService.Review r) {
      return new ReviewView(ListedView.of(r.request()), r.blockers());
    }
  }

  public record PageView(List<ListedView> items, long total, int page, int size) {
    public static PageView of(ErasureService.Page p) {
      return new PageView(p.items().stream().map(ListedView::of).toList(), p.total(), p.page(), p.size());
    }
  }
}
