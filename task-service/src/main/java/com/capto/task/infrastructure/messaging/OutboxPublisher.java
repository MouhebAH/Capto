package com.capto.task.infrastructure.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * Sends the stored events to RabbitMQ and deletes them once the broker has put them in a queue.
 * The others stay in the table and are sent again on the next run, so a consumer can receive an event twice.
 */
@Component
class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private static final int BATCH_SIZE = 100;
    private static final int CONFIRM_TIMEOUT_SECONDS = 5;

    private final JdbcClient jdbc;
    private final RabbitTemplate rabbit;

    OutboxPublisher(JdbcClient jdbc, RabbitTemplate rabbit) {
        this.jdbc = jdbc;
        this.rabbit = rabbit;
    }

    @Scheduled(fixedDelayString = "${capto.outbox.publish-interval}")
    @Transactional
    void publish() {
        // The lock keeps two instances of the service from sending the same events.
        List<StoredEvent> events = jdbc.sql("""
                        SELECT id, routing_key, payload FROM outbox_event ORDER BY id LIMIT :size FOR UPDATE
                        """)
                .param("size", BATCH_SIZE)
                .query(StoredEvent.class)
                .list();
        if (events.isEmpty()) {
            return;
        }
        List<Long> delivered = deliver(events);
        if (!delivered.isEmpty()) {
            jdbc.sql("DELETE FROM outbox_event WHERE id IN (:ids)").param("ids", delivered).update();
        }
        if (delivered.size() < events.size()) {
            log.warn("{} events could not be delivered, they will be sent again", events.size() - delivered.size());
        }
    }

    private List<Long> deliver(List<StoredEvent> events) {
        Map<Long, CorrelationData> sent = new LinkedHashMap<>();
        try {
            for (StoredEvent event : events) {
                CorrelationData correlation = new CorrelationData(String.valueOf(event.id()));
                rabbit.send(MessagingConfiguration.EXCHANGE, event.routingKey(), message(event), correlation);
                sent.put(event.id(), correlation);
            }
        } catch (AmqpException exception) {
            log.warn("RabbitMQ is not available: {}", exception.getMessage());
        }
        return sent.entrySet().stream().filter(entry -> isDelivered(entry.getValue())).map(Map.Entry::getKey).toList();
    }

    /** RabbitMQ also confirms a message that no queue receives, but returns it first. */
    private static boolean isDelivered(CorrelationData correlation) {
        try {
            return correlation.getFuture().get(CONFIRM_TIMEOUT_SECONDS, TimeUnit.SECONDS).ack()
                    && correlation.getReturned() == null;
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            return false;
        } catch (ExecutionException | TimeoutException exception) {
            return false;
        }
    }

    /** The id grows with each event: a consumer uses it to ignore an event older than the last one it handled. */
    private static Message message(StoredEvent event) {
        return MessageBuilder.withBody(event.payload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setHeader("revision", event.id())
                .build();
    }

    record StoredEvent(long id, String routingKey, String payload) {
    }
}
