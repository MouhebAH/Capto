package com.capto.reminder.infrastructure.messaging;

import com.capto.reminder.application.ReminderService;
import com.capto.reminder.domain.Owner;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Any exception makes RabbitMQ deliver the message again, then move it to the dead letter queue. */
@Component
class EngagementEventListener {

    private final ReminderService service;
    private final JsonMapper json;

    EngagementEventListener(ReminderService service, JsonMapper json) {
        this.service = service;
        this.json = json;
    }

    @RabbitListener(queues = MessagingConfiguration.QUEUE)
    void receive(Message message) {
        Number revision = message.getMessageProperties().getHeader("revision");
        Objects.requireNonNull(revision, "The message has no revision");
        String type = message.getMessageProperties().getReceivedRoutingKey();
        switch (type) {
            case MessagingConfiguration.CONFIRMED -> {
                var event = json.readValue(message.getBody(), EngagementConfirme.class);
                var owner = new Owner(event.ownerId(), event.ownerEmail());
                service.engagementConfirmed(event.engagementId(), owner, event.title(), event.dueAt(),
                        revision.longValue());
            }
            case MessagingConfiguration.CLOSED -> {
                var event = json.readValue(message.getBody(), EngagementCloture.class);
                service.engagementClosed(event.engagementId(), revision.longValue());
            }
            default -> throw new IllegalArgumentException("Unknown event " + type);
        }
    }

    record EngagementConfirme(UUID engagementId, String ownerId, String ownerEmail, String title, Instant dueAt) {

        EngagementConfirme {
            Objects.requireNonNull(engagementId, "engagementId");
            Objects.requireNonNull(ownerId, "ownerId");
            Objects.requireNonNull(ownerEmail, "ownerEmail");
            Objects.requireNonNull(title, "title");
            Objects.requireNonNull(dueAt, "dueAt");
        }
    }

    record EngagementCloture(UUID engagementId) {

        EngagementCloture {
            Objects.requireNonNull(engagementId, "engagementId");
        }
    }
}
