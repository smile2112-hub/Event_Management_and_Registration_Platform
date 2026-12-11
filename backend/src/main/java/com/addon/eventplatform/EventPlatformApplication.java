package com.addon.eventplatform;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Bootstraps the Spring Boot application and its REST API. */
@SpringBootApplication
public class EventPlatformApplication {
    /** Starts the embedded server and initializes configured persistence and security components. */
    public static void main(String[] args) {
        SpringApplication.run(EventPlatformApplication.class, args);
    }
}
