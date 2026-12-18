package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.NotNull;import jakarta.validation.constraints.NotBlank;import jakarta.validation.constraints.Size;import java.util.UUID;
/**
 * Validated request data accepted by the communication module's API.
 */
public record MessageRequest(@NotNull UUID senderId,@NotNull UUID recipientId,@NotBlank @Size(max=3000) String body){}
