package com.edudrive;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Point d'entrée commun : Spring détecte les composants de tous les modules sous com.edudrive. */
@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "EduDrive Manager", version = "v1"))
public class EduDriveApplication {

    public static void main(String[] args) {
        SpringApplication.run(EduDriveApplication.class, args);
    }
}
