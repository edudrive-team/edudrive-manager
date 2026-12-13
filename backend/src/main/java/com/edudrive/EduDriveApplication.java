package com.edudrive;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class EduDriveApplication {
    public static void main(String[] args) {
        SpringApplication.run(EduDriveApplication.class, args);
    }
}
