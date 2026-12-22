package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.infrastructure.persistence.entity.TechnicalInspectionEntity;import java.time.LocalDate;import java.util.UUID;
/** Données renvoyées pour un contrôle technique. */
public record InspectionResponse(UUID id,LocalDate inspectedAt,LocalDate validUntil,String result,String documentKey){
    public static InspectionResponse from(TechnicalInspectionEntity i){return new InspectionResponse(i.getId(),i.getInspectedAt(),i.getValidUntil(),i.getResult(),i.getDocumentKey());}
}
