package com.capto.gateway;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;

/** The registry is replaced by a static list, and the services by a server that echoes the path it receives. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/",
        "eureka.client.enabled=false"})
class DynamicRoutingIT {

    private static final HttpServer BACKEND = startBackend();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void registry(DynamicPropertyRegistry properties) {
        String uri = "http://localhost:" + BACKEND.getAddress().getPort();
        String instances = "spring.cloud.discovery.client.simple.instances.";
        properties.add(instances + "task-service[0].uri", () -> uri);
        properties.add(instances + "task-service[0].metadata.exposed", () -> "true");
        properties.add(instances + "internal-service[0].uri", () -> uri);
    }

    @AfterAll
    static void stopBackend() {
        BACKEND.stop(0);
    }

    @Test
    void routesToAnExposedServiceWithoutThePrefix() {
        client().get().uri("/api/task-service/engagements?status=OPEN").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("/engagements?status=OPEN");
    }

    @Test
    void hidesServicesThatAreNotExposed() {
        client().get().uri("/api/internal-service/anything").exchange().expectStatus().isNotFound();
    }

    private WebTestClient client() {
        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    private static HttpServer startBackend() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                byte[] body = exchange.getRequestURI().toString().getBytes();
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
