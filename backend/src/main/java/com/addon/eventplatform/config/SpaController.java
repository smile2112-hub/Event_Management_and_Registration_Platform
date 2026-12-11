package com.addon.eventplatform.config;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** Serves the built React application for routes that are handled by the browser. */
@Controller
public class SpaController {
    @GetMapping({
        "/", "/login", "/register", "/dashboard", "/events/new",
        "/events/{id}", "/events/{id}/edit", "/event/{slug}"
    })
    public String index() {
        return "forward:/index.html";
    }
}
