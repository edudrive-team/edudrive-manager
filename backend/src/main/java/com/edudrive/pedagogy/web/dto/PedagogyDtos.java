// pedagogy/web/dto/PedagogyDtos.java
package com.edudrive.pedagogy.web.dto;

import com.edudrive.pedagogy.domain.model.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.*;

public final class PedagogyDtos {
    private PedagogyDtos() { }

    public record ItemRequest(@NotNull Long competencyId, @Min(0) @Max(4) int level,
                              @Size(max = 1000) String comment) {
        public AssessmentItem toItem() {
            return new AssessmentItem(competencyId, CompetencyLevel.fromValue(level), comment);
        }
    }
    public record AssessmentRequest(@NotNull UUID lessonId, @NotNull UUID studentId,
                                    @Size(max = 2000) String comment,
                                    @NotEmpty List<@Valid ItemRequest> items) { }
    public record NoteRequest(@NotBlank @Size(max = 2000) String content) { }
    public record CompetencyRequest(@NotBlank String code, @NotBlank String label,
                                    @NotBlank String domainCode, @NotBlank String domainLabel) { }
    public record SessionRequest(@NotNull UUID studentId, String qrToken, Instant at) { }
    public record ConsentRequest(boolean granted) { }
    public record PointRequest(@Min(-90) @Max(90) double latitude,
                               @Min(-180) @Max(180) double longitude, @NotNull Instant recordedAt) { }
    public record TrackRequest(@NotNull UUID studentId, @NotEmpty List<@Valid PointRequest> points) { }
    public record SignatureRequest(@NotBlank @Size(max = 500000) String pngBase64) { }
}