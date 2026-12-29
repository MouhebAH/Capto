package com.capto.task.infrastructure.messaging;

import com.capto.task.application.EngagementEvents;
import com.capto.task.application.User;
import com.capto.task.domain.Engagement;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

/**
 * Stores the events in the database, in the same transaction as the engagement. They are sent to RabbitMQ
 * afterwards by {@link OutboxPublisher}, so an event exists if and only if the change was saved.
 */
@Component
@Transactional(propagation = Propagation.MANDATORY)
class OutboxEngagementEvents implements EngagementEvents {

    private final JdbcClient jdbc;
    private final JsonMapper json;

    OutboxEngagementEvents(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public void confirmed(Engagement engagement, User owner) {
        store("engagement.confirme", new EngagementConfirme(engagement.id(), owner.id(), owner.email(),
                engagement.title(), engagement.dueAt()));
    }

    @Override
    public void closed(UUID engagementId) {
        store("engagement.cloture", new EngagementCloture(engagementId));
    }

    private void store(String routingKey, Object event) {
        jdbc.sql("INSERT INTO outbox_event (routing_key, payload) VALUES (:routingKey, :payload)")
                .param("routingKey", routingKey)
                .param("payload", json.writeValueAsString(event))
                .update();
    }
}
