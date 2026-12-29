package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;

/** Le compte auteur provient du JWT. */
public record FeedbackRequest(@NotNull UUID targetId, UUID lessonReference,
        @Min(1) @Max(5) int rating, @Size(max=2000) String comment) {}
