package com.capto.e2e;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class EngagementJourneyIT {

    private final String token = CaptoStack.signUp("engagement@capto.test");
    private final RestClient tasks = CaptoStack.client("task-service", token);

    @Test
    void followsAnEngagementFromCreationToCompletion() {
        var created = tasks.post().uri("/engagements").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Call the bank", "dueAt", "2027-01-15T10:00:00+01:00", "priority", "LOW"))
                .retrieve().toEntity(JsonNode.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        String id = created.getBody().get("id").asString();
        assertThat(ids("OPEN")).contains(id);

        tasks.post().uri("/engagements/{id}/complete", id).retrieve().toBodilessEntity();

        assertThat(ids("OPEN")).doesNotContain(id);
        assertThat(ids("DONE")).contains(id);
    }

    private Iterable<String> ids(String status) {
        return tasks.get().uri("/engagements?status={status}", status).retrieve().body(JsonNode.class)
                .get("items").valueStream().map(item -> item.get("id").asString()).toList();
    }
}
