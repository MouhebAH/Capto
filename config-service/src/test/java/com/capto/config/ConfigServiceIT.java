package com.capto.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class ConfigServiceIT {

    @LocalServerPort
    private int port;

    @Test
    void combinesSharedAndServiceSettings() {
        String config = RestClient.create("http://localhost:" + port)
                .get().uri("/task-service/default").retrieve().body(String.class);

        assertThat(config).contains("spring.datasource.url", "eureka.client.service-url.defaultZone");
    }
}
