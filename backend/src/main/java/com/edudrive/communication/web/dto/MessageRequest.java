package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.*;
import java.util.UUID;

/** Le compte expéditeur provient du JWT. */
public record MessageRequest(@NotNull UUID recipientId, @NotBlank @Size(max=3000) String body) {}
