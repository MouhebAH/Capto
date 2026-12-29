package com.capto.reminder.infrastructure.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class MessagingConfiguration {

    static final String QUEUE = "reminder-service.engagements";
    static final String DEAD_LETTER_QUEUE = QUEUE + ".dlq";
    static final String CONFIRMED = "engagement.confirme";
    static final String CLOSED = "engagement.cloture";

    /** The exchange belongs to task-service. It is declared here too, so the services can start in any order. */
    @Bean
    Declarables engagementQueue() {
        TopicExchange exchange = new TopicExchange("capto.engagements");
        Queue deadLetters = QueueBuilder.durable(DEAD_LETTER_QUEUE).build();
        Queue queue = QueueBuilder.durable(QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(DEAD_LETTER_QUEUE)
                .build();
        Binding confirmed = BindingBuilder.bind(queue).to(exchange).with(CONFIRMED);
        Binding closed = BindingBuilder.bind(queue).to(exchange).with(CLOSED);
        return new Declarables(exchange, deadLetters, queue, confirmed, closed);
    }
}
