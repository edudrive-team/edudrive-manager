package com.edudrive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Component of the application module. This type keeps its responsibility within the package layer indicated by its location.
 */
@SpringBootApplication
@EnableScheduling
public class EduDriveApplication {
    public static void main(String[] args) {
        SpringApplication.run(EduDriveApplication.class, args);
    }
}
