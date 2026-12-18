package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.*;import java.util.UUID;
/**
 * Validated request data accepted by the communication module's API.
 */
public record FeedbackRequest(@NotNull UUID authorId,@NotNull UUID targetId,UUID lessonReference,@Min(1) @Max(5) int rating,@Size(max=2000) String comment){}
