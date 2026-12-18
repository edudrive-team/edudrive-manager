package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.infrastructure.persistence.entity.TechnicalInspectionEntity;import java.time.LocalDate;import java.util.UUID;
/**
 * Response data returned by the fleet module's API.
 */
public record InspectionResponse(UUID id,LocalDate inspectedAt,LocalDate validUntil,String result,String documentKey){
    public static InspectionResponse from(TechnicalInspectionEntity i){return new InspectionResponse(i.getId(),i.getInspectedAt(),i.getValidUntil(),i.getResult(),i.getDocumentKey());}
}
