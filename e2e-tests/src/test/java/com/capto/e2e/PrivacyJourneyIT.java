package com.capto.e2e;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import tools.jackson.databind.JsonNode;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PrivacyJourneyIT {

    @Test
    void eachUserOnlySeesTheirOwnEngagements() {
        var mouheb = CaptoStack.client("task-service", CaptoStack.signUp("mouheb@capto.test"));
        var sarra = CaptoStack.client("task-service", CaptoStack.signUp("sarra@capto.test"));
        String id = mouheb.post().uri("/engagements").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Call the doctor", "dueAt", "2027-01-15T10:00:00Z", "priority", "LOW"))
                .retrieve().body(JsonNode.class).get("id").asString();

        assertThat(sarra.get().uri("/engagements").retrieve().body(JsonNode.class).get("total").asInt()).isZero();
        assertThatThrownBy(() -> sarra.get().uri("/engagements/{id}", id).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.NotFound.class);
        assertThat(mouheb.get().uri("/engagements").retrieve().body(JsonNode.class).get("total").asInt()).isOne();
    }

    @ParameterizedTest
    @CsvSource({"task-service,/engagements", "capture-service,/captures", "reminder-service,/rappels"})
    void nothingIsReadableWithoutSigningIn(String service, String path) {
        assertThatThrownBy(() -> CaptoStack.anonymousClient(service).get().uri(path).retrieve().toBodilessEntity())
                .isInstanceOf(HttpClientErrorException.Unauthorized.class);
    }
}
