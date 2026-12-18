package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.NotBlank;import jakarta.validation.constraints.NotNull;import jakarta.validation.constraints.Pattern;import jakarta.validation.constraints.Size;import java.util.UUID;
/**
 * Validated request data accepted by the communication module's API.
 */
public record AlertRequest(@NotNull UUID creatorId,@NotBlank @Pattern(regexp="EMERGENCY|APPROACH|FLEET") String alertType,UUID lessonReference,@NotBlank @Size(max=1200) String details){}
