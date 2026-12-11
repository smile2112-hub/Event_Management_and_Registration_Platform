package com.addon.eventplatform.event;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Provides public event details and guest registration without organization login. */
@RestController
@RequestMapping("/api/public/events")
public class PublicEventController {
    private final EventService service;

    public PublicEventController(EventService service) {
        this.service = service;
    }

    /** Returns public content for a published event. */
    @GetMapping("/{slug}")
    public ApiModels.EventView get(@PathVariable String slug) {
        return service.getPublic(slug);
    }

    /** Registers a guest for an available ticket category. */
    @PostMapping("/{slug}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiModels.RegistrationView register(@PathVariable String slug,
                                               @RequestBody ApiModels.RegistrationRequest request) {
        return service.register(slug, request);
    }
}
