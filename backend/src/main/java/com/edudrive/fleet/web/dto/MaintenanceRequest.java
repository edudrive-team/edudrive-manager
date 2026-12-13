package com.edudrive.fleet.web.dto;
import jakarta.validation.constraints.*; import java.time.LocalDate;
public record MaintenanceRequest(LocalDate dueDate,@Min(0) Integer dueOdometerKm,@NotBlank @Size(max=1000) String description){}
