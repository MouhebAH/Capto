package com.capto.task;

import com.capto.task.application.EngagementEvents;
import com.capto.task.application.EngagementService;
import com.capto.task.application.User;
import com.capto.task.domain.Engagement;
import com.capto.task.domain.Priority;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@IntegrationTest
class EngagementEventsIT {

    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");
    private static final User USER = new User("mouheb", "mouheb@capto.test");
    private static final Queue QUEUE = new Queue("test-consumer", true);

    @Autowired
    private EngagementService service;

    @Autowired
    private EngagementEvents events;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private AmqpAdmin admin;

    @Autowired
    private TopicExchange exchange;

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper json;

    @BeforeEach
    void emptyOutbox() {
        jdbc.update("DELETE FROM outbox_event");
    }

    @AfterEach
    void removeConsumer() {
        admin.deleteQueue(QUEUE.getName());
    }

    @Test
    void publishesTheDeadlineThenTheCompletion() {
        startConsumer();
        Engagement engagement = service.create(USER, UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);
        service.complete(USER.id(), engagement.id());

        Message confirmed = receive();
        JsonNode content = json.readTree(confirmed.getBody());
        assertThat(confirmed.getMessageProperties().getReceivedRoutingKey()).isEqualTo("engagement.confirme");
        assertThat(content.get("engagementId").asString()).isEqualTo(engagement.id().toString());
        assertThat(content.get("ownerId").asString()).isEqualTo("mouheb");
        assertThat(content.get("ownerEmail").asString()).isEqualTo("mouheb@capto.test");
        assertThat(content.get("title").asString()).isEqualTo("Submit the report");
        assertThat(content.get("dueAt").asString()).isEqualTo("2026-12-31T22:59:00Z");

        Message closed = receive();
        assertThat(closed.getMessageProperties().getReceivedRoutingKey()).isEqualTo("engagement.cloture");
        assertThat(revision(closed)).isGreaterThan(revision(confirmed));
        await().untilAsserted(() -> assertThat(storedEvents()).isZero());
    }

    @Test
    void keepsTheEventUntilAConsumerExists() {
        service.create(USER, UUID.randomUUID(), "Submit the report", DEADLINE, Priority.HIGH);

        await().during(Duration.ofSeconds(1)).atMost(Duration.ofSeconds(3)).until(() -> storedEvents() == 1);

        startConsumer();
        assertThat(receive()).isNotNull();
        await().untilAsserted(() -> assertThat(storedEvents()).isZero());
    }

    @Test
    void storesNoEventWhenTheChangeIsNotSaved() {
        Engagement engagement = Engagement.open(UUID.randomUUID(), USER.id(), "Submit", DEADLINE, Priority.LOW,
                DEADLINE);

        assertThatThrownBy(() -> transaction.executeWithoutResult(status -> {
            events.confirmed(engagement, USER);
            throw new IllegalStateException("the database refuses the change");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(storedEvents()).isZero();
    }

    private void startConsumer() {
        admin.declareExchange(exchange);
        admin.declareQueue(QUEUE);
        Binding binding = BindingBuilder.bind(QUEUE).to(exchange).with("engagement.*");
        admin.declareBinding(binding);
    }

    private Message receive() {
        Message message = rabbit.receive(QUEUE.getName(), 10_000);
        assertThat(message).as("message received from RabbitMQ").isNotNull();
        return message;
    }

    private int storedEvents() {
        return jdbc.queryForObject("SELECT count(*) FROM outbox_event", Integer.class);
    }

    private static long revision(Message message) {
        return ((Number) message.getMessageProperties().getHeader("revision")).longValue();
    }
}
