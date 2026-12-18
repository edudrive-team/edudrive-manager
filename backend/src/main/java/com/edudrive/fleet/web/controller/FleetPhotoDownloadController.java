package com.edudrive.fleet.web.controller;

import com.edudrive.fleet.application.service.FleetPhotoService;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

/**
 * REST controller for the fleet module. It translates HTTP input into application calls and serializes the returned data.
 */
@RestController @RequestMapping("/api/fleet/photos")
public class FleetPhotoDownloadController {
    private final FleetPhotoService photos;public FleetPhotoDownloadController(FleetPhotoService photos){this.photos=photos;}
    /** HTTP GET endpoint for /{photoId}. */
    @GetMapping("/{photoId}") public ResponseEntity<byte[]> get(@PathVariable("photoId") UUID photoId){
        FleetPhotoService.StoredPhoto photo=photos.load(photoId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.contentType())).header(HttpHeaders.CACHE_CONTROL,"private, max-age=300").body(photo.bytes());
    }
}
