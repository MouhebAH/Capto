package com.capto.e2e;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import tools.jackson.databind.JsonNode;

import java.io.File;
import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.awaitility.Awaitility.await;

/** The real stack from compose.yaml with a fake Gemini, started once and shared by all the journeys. */
final class CaptoStack {

    private static final String GATEWAY = "gateway-service";
    private static final int GATEWAY_PORT = 8080;
    private static final String KEYCLOAK = "keycloak";
    private static final int KEYCLOAK_PORT = 8080;
    private static final String MAILBOX = "mailpit";
    private static final int MAILBOX_PORT = 8025;
    static final String PASSWORD = "correct horse battery";
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(4);

    private static final ComposeContainer STACK =
            new ComposeContainer(new File("../compose.yaml"), new File("compose.e2e.yaml"))
                    .withBuild(true)
                    .withExposedService(GATEWAY, GATEWAY_PORT, Wait.forHttp("/actuator/health")
                            .withStartupTimeout(STARTUP_TIMEOUT))
                    .withExposedService(KEYCLOAK, KEYCLOAK_PORT, Wait.forHttp("/realms/capto")
                            .withStartupTimeout(STARTUP_TIMEOUT))
                    .withExposedService(MAILBOX, MAILBOX_PORT);

    static {
        STACK.start();
        waitForRoutes(signUp("startup@capto.test"));
    }

    private CaptoStack() {
    }

    /** Creates an account whose email is already verified, and returns a token of this user. */
    static String signUp(String email) {
        String admin = token("master", "admin-cli", "admin", "admin");
        keycloak().post().uri("/admin/realms/capto/users")
                .headers(headers -> headers.setBearerAuth(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("username", email, "email", email, "emailVerified", true, "enabled", true,
                        "firstName", "Test", "lastName", "User",
                        "credentials", List.of(Map.of("type", "password", "value", PASSWORD))))
                .retrieve().toBodilessEntity();
        return token("capto", "capto-dev", email, PASSWORD);
    }

    /** Only talks to the gateway, as a client would. */
    static RestClient client(String service, String token) {
        return anonymousClient(service).mutate()
                .defaultHeaders(headers -> headers.setBearerAuth(token)).build();
    }

    static RestClient anonymousClient(String service) {
        return RestClient.create(url(GATEWAY, GATEWAY_PORT) + "/api/" + service);
    }

    /** Address published by compose.yaml, the only one Keycloak accepts to come back to after signing in. */
    static String webPage() {
        return "http://localhost:" + GATEWAY_PORT;
    }

    static RestClient mailbox() {
        return RestClient.create(url(MAILBOX, MAILBOX_PORT) + "/api/v1");
    }

    private static String token(String realm, String client, String username, String password) {
        var form = new LinkedMultiValueMap<String, String>();
        form.add("grant_type", "password");
        form.add("client_id", client);
        form.add("username", username);
        form.add("password", password);
        return keycloak().post().uri("/realms/{realm}/protocol/openid-connect/token", realm)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(JsonNode.class).get("access_token").asString();
    }

    private static void waitForRoutes(String token) {
        Map.of("task-service", "/engagements", "capture-service", "/captures", "reminder-service", "/rappels")
                .forEach((service, path) -> await().pollInSameThread().atMost(STARTUP_TIMEOUT).ignoreExceptions()
                        .until(() -> client(service, token).get().uri(path).retrieve().toBodilessEntity()
                                .getStatusCode() == HttpStatus.OK));
    }

    private static RestClient keycloak() {
        return RestClient.create(url(KEYCLOAK, KEYCLOAK_PORT));
    }

    private static String url(String service, int port) {
        return "http://%s:%d".formatted(STACK.getServiceHost(service, port), STACK.getServicePort(service, port));
    }
}
