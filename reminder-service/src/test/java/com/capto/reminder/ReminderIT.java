package com.capto.reminder;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.GenericContainer;
import tools.jackson.databind.JsonNode;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static com.capto.reminder.SignedInUser.as;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@IntegrationTest
@TestPropertySource(properties = {
        "capto.reminders.before=1h",
        "spring.rabbitmq.listener.simple.retry.initial-interval=50ms"})
class ReminderIT {

    private final UUID engagement = UUID.randomUUID();

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private GenericContainer<?> mailpit;

    private RestClient mailbox;

    @BeforeEach
    void empty() {
        jdbc.update("DELETE FROM rappel");
        jdbc.update("DELETE FROM tracked_engagement");
        mailbox = RestClient.create("http://%s:%d/api/v1".formatted(mailpit.getHost(), mailpit.getMappedPort(8025)));
        mailbox.delete().uri("/messages").retrieve().toBodilessEntity();
    }

    @Test
    void sendsOneEmailEvenIfTheEventArrivesTwice() throws Exception {
        Instant dueAt = inOneHourAnd(Duration.ofSeconds(2));
        confirm(1, "Déposer le rapport", dueAt);
        confirm(1, "Déposer le rapport", dueAt);

        await().atMost(Duration.ofSeconds(15)).untilAsserted(() -> assertThat(emails()).hasSize(1));
        await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3)).until(() -> emails().size() == 1);

        JsonNode email = emails().getFirst();
        assertThat(email.get("Subject").asString()).isEqualTo("Reminder: Déposer le rapport");
        assertThat(email.get("To").get(0).get("Address").asString()).isEqualTo("mouheb@capto.test");
        mvc.perform(get("/rappels").param("status", "SENT"))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.items[0].engagementId").value(engagement.toString()))
                .andExpect(jsonPath("$.items[0].sentAt").isNotEmpty());
    }

    @Test
    void sendsNothingForACompletedEngagement() throws Exception {
        confirm(1, "Submit the report", inOneHourAnd(Duration.ofSeconds(3)));
        send("engagement.cloture", 2, "{\"engagementId\": \"%s\"}".formatted(engagement));

        await().untilAsserted(() -> mvc.perform(get("/rappels"))
                .andExpect(jsonPath("$.items[0].status").value("CANCELLED")));
        await().during(Duration.ofSeconds(4)).atMost(Duration.ofSeconds(6)).until(() -> emails().isEmpty());
    }

    @Test
    void setsAsideAMessageThatCannotBeProcessed() {
        send("engagement.confirme", 1, "not json");

        Message deadLetter = rabbit.receive("reminder-service.engagements.dlq", 15_000);

        assertThat(deadLetter).isNotNull();
        assertThat(new String(deadLetter.getBody())).isEqualTo("not json");
    }

    @Test
    void rejectsInvalidParameters() throws Exception {
        mvc.perform(get("/rappels").param("status", "UNKNOWN")).andExpect(status().isBadRequest());
        mvc.perform(get("/rappels").param("size", "0")).andExpect(status().isBadRequest());
    }

    @Test
    void hidesTheRemindersOfAnotherUser() throws Exception {
        confirm(1, "Submit the report", inOneHourAnd(Duration.ofDays(1)));

        await().untilAsserted(() -> mvc.perform(get("/rappels")).andExpect(jsonPath("$.total").value(1)));

        mvc.perform(get("/rappels").with(as("sarra"))).andExpect(jsonPath("$.total").value(0));
        mvc.perform(get("/rappels").param("status", "PLANNED").with(as("sarra")))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void refusesARequestWithoutToken() throws Exception {
        mvc.perform(get("/rappels").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health").with(anonymous())).andExpect(status().isOk());
    }

    private static Instant inOneHourAnd(Duration delay) {
        return Instant.now().plus(1, ChronoUnit.HOURS).plus(delay).truncatedTo(ChronoUnit.MILLIS);
    }

    private void confirm(long revision, String title, Instant dueAt) {
        send("engagement.confirme", revision, """
                {"engagementId": "%s", "ownerId": "mouheb", "ownerEmail": "mouheb@capto.test", "title": "%s",
                 "dueAt": "%s"}
                """.formatted(engagement, title, dueAt));
    }

    private void send(String routingKey, long revision, String body) {
        rabbit.send("capto.engagements", routingKey,
                MessageBuilder.withBody(body.getBytes()).setHeader("revision", revision).build());
    }

    private List<JsonNode> emails() {
        return mailbox.get().uri("/messages").retrieve().body(JsonNode.class).get("messages").valueStream().toList();
    }
}
