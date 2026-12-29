package com.capto.reminder;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Starts the service once for all the integration tests, with real PostgreSQL, RabbitMQ and SMTP servers. */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/,"
                + "file:../config-service/src/main/resources/configurations/reminder-service.yml",
        "eureka.client.enabled=false",
        "capto.reminders.check-interval=200ms",
        "capto.reminders.recipient=mouheb@capto.test"})
@AutoConfigureMockMvc
@Import(IntegrationTest.Containers.class)
@interface IntegrationTest {

    @TestConfiguration(proxyBeanMethods = false)
    class Containers {

        @Bean
        @ServiceConnection
        PostgreSQLContainer postgres() {
            return new PostgreSQLContainer("postgres:17-alpine");
        }

        @Bean
        @ServiceConnection
        RabbitMQContainer rabbitmq() {
            return new RabbitMQContainer("rabbitmq:4-management-alpine");
        }

        @Bean
        GenericContainer<?> mailpit() {
            return new GenericContainer<>("axllent/mailpit:v1.35.1").withExposedPorts(1025, 8025);
        }

        @Bean
        DynamicPropertyRegistrar mailServer(GenericContainer<?> mailpit) {
            return properties -> {
                properties.add("spring.mail.host", mailpit::getHost);
                properties.add("spring.mail.port", () -> mailpit.getMappedPort(1025));
            };
        }
    }
}
