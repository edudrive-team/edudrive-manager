package com.edudrive.fleet.application.service;

import com.edudrive.fleet.infrastructure.persistence.entity.*;
import com.edudrive.fleet.infrastructure.persistence.repository.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException; import java.nio.file.*; import java.util.UUID;

/**
 * Application service for the fleet module. It coordinates the module's use cases and business rules.
 */
@Service
public class FleetPhotoService {
    private final VehicleJpaRepository vehicles; private final VehicleIncidentJpaRepository incidents; private final VehiclePhotoJpaRepository photos;
    private final Path root;
    public FleetPhotoService(VehicleJpaRepository vehicles,VehicleIncidentJpaRepository incidents,VehiclePhotoJpaRepository photos,
                             @Value("${edudrive.storage.fleet-dir:./data/fleet-photos}") String root){
        this.vehicles=vehicles;this.incidents=incidents;this.photos=photos;this.root=Path.of(root).toAbsolutePath().normalize();
    }
    @Transactional
    public VehiclePhotoEntity upload(UUID vehicleId,UUID incidentId,MultipartFile file){
        if(file.isEmpty()||file.getSize()>8_000_000)throw new IllegalArgumentException("Photo vide ou supérieure à 8 Mo");
        String type=file.getContentType();String ext=switch(type==null?"":type){case "image/jpeg"->".jpg";case "image/png"->".png";case "image/webp"->".webp";default->throw new IllegalArgumentException("Format autorisé : JPEG, PNG ou WebP");};
        try{if(!matchesSignature(file.getBytes(),type))throw new IllegalArgumentException("Le contenu ne correspond pas au format image annoncé");}
        catch(IOException error){throw new IllegalArgumentException("Photo illisible",error);}
        VehicleEntity vehicle=vehicles.findById(vehicleId).orElseThrow(()->new IllegalArgumentException("Véhicule introuvable"));
        VehicleIncidentEntity incident=null;
        if(incidentId!=null)incident=incidents.findById(incidentId).filter(i->i.getVehicle().getId().equals(vehicleId)).orElseThrow(()->new IllegalArgumentException("Incident introuvable pour ce véhicule"));
        String key=UUID.randomUUID()+ext;Path target=root.resolve(key).normalize();
        if(!target.getParent().equals(root))throw new IllegalStateException("Invalid storage key");
        try{Files.createDirectories(root);try(var input=file.getInputStream()){Files.copy(input,target,StandardCopyOption.REPLACE_EXISTING);}}
        catch(IOException error){throw new IllegalStateException("Impossible d'enregistrer la photo",error);}
        try{return photos.save(new VehiclePhotoEntity(vehicle,incident,key,type));}
        catch(RuntimeException error){try{Files.deleteIfExists(target);}catch(IOException ignored){}throw error;}
    }
    public StoredPhoto load(UUID photoId){
        VehiclePhotoEntity photo=photos.findById(photoId).orElseThrow(()->new IllegalArgumentException("Photo introuvable"));
        Path target=root.resolve(Path.of(photo.getStorageKey()).getFileName()).normalize();
        if(!target.getParent().equals(root))throw new IllegalStateException("Invalid storage key");
        try{return new StoredPhoto(photo.getContentType(),Files.readAllBytes(target));}
        catch(IOException error){throw new IllegalStateException("Photo indisponible",error);}
    }
    private boolean matchesSignature(byte[] b,String type){
        if("image/jpeg".equals(type))return b.length>=3&&(b[0]&255)==0xff&&(b[1]&255)==0xd8&&(b[2]&255)==0xff;
        if("image/png".equals(type))return b.length>=8&&(b[0]&255)==0x89&&b[1]=='P'&&b[2]=='N'&&b[3]=='G';
        return "image/webp".equals(type)&&b.length>=12&&b[0]=='R'&&b[1]=='I'&&b[2]=='F'&&b[3]=='F'&&b[8]=='W'&&b[9]=='E'&&b[10]=='B'&&b[11]=='P';
    }
    public record StoredPhoto(String contentType,byte[] bytes){}
}
