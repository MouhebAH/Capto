package com.capto.e2e;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

/** In this stack, reminders are sent one hour before the deadline. */
class ReminderJourneyIT {

    private static final String EMAIL = "reminder@capto.test";

    private final String token = CaptoStack.signUp(EMAIL);
    private final RestClient tasks = CaptoStack.client("task-service", token);
    private final RestClient reminders = CaptoStack.client("reminder-service", token);
    private final RestClient mailbox = CaptoStack.mailbox();

    @Test
    void emailsTheUserBeforeTheDeadlineUnlessTheTaskIsDone() {
        Instant dueAt = Instant.now().plus(Duration.ofHours(1)).plusSeconds(10);
        create("Submit the report", dueAt);
        String done = create("Book the train", dueAt);
        tasks.post().uri("/engagements/{id}/complete", done).retrieve().toBodilessEntity();

        await().atMost(Duration.ofSeconds(40)).untilAsserted(() ->
                assertThat(emailsAbout("Submit the report")).isEqualTo(1));

        assertThat(statusOfReminder(done)).isEqualTo("CANCELLED");
        assertThat(emailsAbout("Book the train")).isZero();
    }

    private String create(String title, Instant dueAt) {
        return tasks.post().uri("/engagements").contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", title, "dueAt", dueAt, "priority", "HIGH"))
                .retrieve().body(JsonNode.class).get("id").asString();
    }

    private String statusOfReminder(String engagementId) {
        return reminders.get().uri("/rappels?size=100").retrieve().body(JsonNode.class).get("items").valueStream()
                .filter(reminder -> reminder.get("engagementId").asString().equals(engagementId))
                .map(reminder -> reminder.get("status").asString())
                .findFirst().orElseThrow();
    }

    private long emailsAbout(String title) {
        return mailbox.get().uri("/messages").retrieve().body(JsonNode.class).get("messages").valueStream()
                .filter(email -> email.get("Subject").asString().equals("Reminder: " + title))
                .filter(email -> email.get("To").get(0).get("Address").asString().equals(EMAIL))
                .count();
    }
}
