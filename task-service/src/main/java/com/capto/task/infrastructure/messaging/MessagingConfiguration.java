package com.capto.task.infrastructure.messaging;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
class MessagingConfiguration {

    static final String EXCHANGE = "capto.engagements";

    @Bean
    TopicExchange engagementExchange() {
        return new TopicExchange(EXCHANGE);
    }
}
