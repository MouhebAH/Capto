package com.capto.gateway;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Tells the web page where to sign in. */
@RestController
class SettingsController {

    private final Settings settings;

    SettingsController(@Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}") String issuer) {
        this.settings = new Settings(issuer);
    }

    @GetMapping("/settings")
    Settings settings() {
        return settings;
    }

    record Settings(String issuer) {
    }
}
