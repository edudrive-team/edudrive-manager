package com.edudrive.fleet.web.controller;

import com.edudrive.fleet.application.service.FleetPhotoService;
import com.edudrive.fleet.infrastructure.persistence.entity.VehiclePhotoEntity;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.util.UUID;

@RestController @RequestMapping("/api/fleet/vehicles/{vehicleId}/photos")
public class FleetPhotoController {
    private final FleetPhotoService photos;public FleetPhotoController(FleetPhotoService photos){this.photos=photos;}
    @PostMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    public PhotoResponse upload(@PathVariable("vehicleId") UUID vehicleId,@RequestParam(name="incidentId",required=false) UUID incidentId,@RequestPart("file") MultipartFile file){
        VehiclePhotoEntity photo=photos.upload(vehicleId,incidentId,file);return new PhotoResponse(photo.getId(),"/api/fleet/photos/"+photo.getId());
    }
    public record PhotoResponse(UUID id,String url){}
}
