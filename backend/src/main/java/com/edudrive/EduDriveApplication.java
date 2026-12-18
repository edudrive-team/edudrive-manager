package com.edudrive;

<<<<<<< HEAD
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Component of the application module. This type keeps its responsibility within the package layer indicated by its location.
 */
@SpringBootApplication
@EnableScheduling
public class EduDriveApplication {
=======
import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.info.Info;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Point d'entrée commun : Spring détecte les composants de tous les modules sous com.edudrive. */
@SpringBootApplication
@OpenAPIDefinition(info = @Info(title = "EduDrive Manager", version = "v1"))
public class EduDriveApplication {

>>>>>>> origin/main
    public static void main(String[] args) {
        SpringApplication.run(EduDriveApplication.class, args);
    }
}
