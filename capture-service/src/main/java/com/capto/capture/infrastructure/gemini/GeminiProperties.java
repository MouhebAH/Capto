package com.capto.capture.infrastructure.gemini;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.net.URI;
import java.time.Duration;
import java.util.List;

/** @param models tried in order: the next one is used when a model is overloaded or out of quota */
@Validated
@ConfigurationProperties("capto.gemini")
record GeminiProperties(String apiKey, @NotNull URI baseUrl, @NotEmpty List<String> models, @NotNull Duration timeout) {

    boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** Keeps the key out of the logs. */
    @Override
    public String toString() {
        return "GeminiProperties[baseUrl=" + baseUrl + ", models=" + models + ", timeout=" + timeout + "]";
    }
}
