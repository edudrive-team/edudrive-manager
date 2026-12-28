package com.edudrive.fleet.web.controller;

import com.edudrive.fleet.application.service.FleetPhotoService;
import com.edudrive.fleet.infrastructure.persistence.entity.VehiclePhotoEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

/** Reçoit les photos destinées à une fiche de véhicule ou à un incident. */
@RestController @RequestMapping("/api/fleet/vehicles/{vehicleId}/photos")
public class FleetPhotoController {
    private final FleetPhotoService photos;public FleetPhotoController(FleetPhotoService photos){this.photos=photos;}
    /** Associe une photo au véhicule et éventuellement à un incident. */
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public PhotoResponse upload(@PathVariable("vehicleId") UUID vehicleId,@RequestParam(name="incidentId",required=false) UUID incidentId,@RequestPart("file") MultipartFile file){
        VehiclePhotoEntity photo=photos.upload(vehicleId,incidentId,file);return new PhotoResponse(photo.getId(),"/api/fleet/photos/"+photo.getId());
    }
    public record PhotoResponse(UUID id,String url){}
}
