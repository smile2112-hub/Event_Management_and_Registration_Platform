package com.addon.eventplatform.config;

import java.util.Arrays;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Restricts credentialed API calls to configured browser origins.
 * The Vite proxy makes local development same-origin; FRONTEND_ORIGIN is for direct API clients.
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {
    private final String[] frontendOrigins;

    /** Registers the allowed origins and rejects an empty configuration rather than opening CORS. */
    public WebConfig(@Value("${FRONTEND_ORIGIN:http://localhost:5173}") String frontendOrigins) {
        this.frontendOrigins = Arrays.stream(frontendOrigins.split(","))
            .map(String::trim)
            .filter(origin -> !origin.isEmpty())
            .toArray(String[]::new);
        if (this.frontendOrigins.length == 0) {
            throw new IllegalArgumentException("FRONTEND_ORIGIN must contain at least one origin");
        }
    }

    /** Allows only the API methods and headers required by the React client. */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
            .allowedOrigins(frontendOrigins)
            .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
            .allowedHeaders("Content-Type", "X-XSRF-TOKEN")
            .allowCredentials(true);
    }
}
