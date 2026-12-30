package com.capto.gateway;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WebConfigurationController {

    private final WebProperties properties;

    WebConfigurationController(WebProperties properties) {
        this.properties = properties;
    }

    @GetMapping("/web-configuration")
    WebProperties webConfiguration() {
        return properties;
    }
}
