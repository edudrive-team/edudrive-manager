package com.edudrive.fleet.web.dto;
import com.edudrive.fleet.infrastructure.persistence.entity.InsuranceEntity;import java.time.LocalDate;import java.util.UUID;
public record InsuranceResponse(UUID id,String insurer,String policyNumber,LocalDate validFrom,LocalDate validUntil,String documentKey){
    public static InsuranceResponse from(InsuranceEntity i){return new InsuranceResponse(i.getId(),i.getInsurer(),i.getPolicyNumber(),i.getValidFrom(),i.getValidUntil(),i.getDocumentKey());}
}
