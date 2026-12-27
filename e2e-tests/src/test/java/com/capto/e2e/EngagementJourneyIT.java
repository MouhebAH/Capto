package com.capto.e2e;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Runs the real stack from compose.yaml and only talks to the gateway, as a client would. */
@Testcontainers
class EngagementJourneyIT {

    private static final String GATEWAY = "gateway-service";
    private static final int GATEWAY_PORT = 8080;

    @Container
    static final ComposeContainer STACK = new ComposeContainer(new File("../compose.yaml"))
            .withBuild(true)
            .withExposedService(GATEWAY, GATEWAY_PORT, Wait.forHttp("/api/task-service/engagements")
                    .forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(4)));

    @Test
    void followsAnEngagementFromCreationToCompletion() {
        RestClient client = RestClient.create("http://%s:%d/api/task-service/engagements".formatted(
                STACK.getServiceHost(GATEWAY, GATEWAY_PORT), STACK.getServicePort(GATEWAY, GATEWAY_PORT)));

        var created = client.post().contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Submit the report", "dueAt", "2026-12-31T23:59:00+01:00", "priority", "HIGH"))
                .retrieve().toEntity(Map.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        Object id = created.getBody().get("id");

        assertThat(ids(client, "OPEN")).containsExactly(id);

        client.post().uri("/{id}/complete", id).retrieve().toBodilessEntity();

        assertThat(ids(client, "OPEN")).isEmpty();
        assertThat(ids(client, "DONE")).containsExactly(id);
    }

    @SuppressWarnings("unchecked")
    private static List<Object> ids(RestClient client, String status) {
        Map<String, Object> page = client.get().uri("?status={status}", status).retrieve().body(Map.class);
        return ((List<Map<String, Object>>) page.get("items")).stream().map(item -> item.get("id")).toList();
    }
}
