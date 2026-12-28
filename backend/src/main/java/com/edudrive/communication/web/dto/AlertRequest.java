package com.edudrive.communication.web.dto;
import jakarta.validation.constraints.DecimalMin;import jakarta.validation.constraints.DecimalMax;import jakarta.validation.constraints.NotBlank;import jakarta.validation.constraints.NotNull;import jakarta.validation.constraints.Pattern;import jakarta.validation.constraints.Size;import java.util.UUID;
/** Données reçues pour une alerte de communication. */
public record AlertRequest(@NotNull UUID creatorId,@NotBlank @Pattern(regexp="EMERGENCY|APPROACH|FLEET") String alertType,UUID lessonReference,@NotBlank @Size(max=1200) String details,
    @DecimalMin("-90") @DecimalMax("90") Double latitude,
    @DecimalMin("-180") @DecimalMax("180") Double longitude){}
