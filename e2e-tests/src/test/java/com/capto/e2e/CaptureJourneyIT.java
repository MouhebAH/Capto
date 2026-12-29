package com.capto.e2e;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CaptureJourneyIT {

    private final String token = CaptoStack.signUp("capture@capto.test");
    private final RestClient captures = CaptoStack.client("capture-service", token);
    private final RestClient tasks = CaptoStack.client("task-service", token);

    @Test
    void turnsAPastedMessageIntoAnEngagement() {
        JsonNode capture = paste();
        JsonNode project = capture.get("suggestions").get(0);
        assertThat(capture.get("status").asString()).isEqualTo("ANALYZED");
        assertThat(project.get("dueAt").asString()).isEqualTo("2026-12-31T22:59:00Z");

        captures.post()
                .uri("/captures/{id}/suggestions/{suggestion}/accept", capture.get("id").asString(),
                        project.get("id").asString())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", project.get("title").asString(), "dueAt", project.get("dueAt").asString(),
                        "priority", project.get("priority").asString()))
                .retrieve().toBodilessEntity();

        JsonNode engagement = tasks.get().uri("/engagements/{id}", project.get("id").asString())
                .retrieve().body(JsonNode.class);
        assertThat(engagement.get("title").asString()).isEqualTo("Submit the mini project");
        assertThat(engagement.get("status").asString()).isEqualTo("OPEN");

        JsonNode pastedAgain = paste().get("suggestions");
        assertThat(pastedAgain.get(0).get("duplicateOf").asString()).isEqualTo(project.get("id").asString());
        assertThat(pastedAgain.get(1).get("duplicateOf").isNull()).isTrue();
    }

    private JsonNode paste() {
        return captures.post().uri("/captures").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("text", "The mini project is due on 31 December before midnight.",
                        "source", "ANNOUNCEMENT"))
                .retrieve().body(JsonNode.class);
    }
}
