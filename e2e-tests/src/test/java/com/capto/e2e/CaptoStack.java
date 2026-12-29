package com.capto.e2e;

import org.springframework.web.client.RestClient;
import org.testcontainers.containers.ComposeContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.containers.wait.strategy.WaitAllStrategy;

import java.io.File;
import java.time.Duration;

/** The real stack from compose.yaml with a fake Gemini, started once and shared by all the journeys. */
final class CaptoStack {

    private static final String GATEWAY = "gateway-service";
    private static final int GATEWAY_PORT = 8080;
    private static final String MAILBOX = "mailpit";
    private static final int MAILBOX_PORT = 8025;
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(4);

    private static final ComposeContainer STACK =
            new ComposeContainer(new File("../compose.yaml"), new File("compose.e2e.yaml"))
                    .withBuild(true)
                    .withExposedService(GATEWAY, GATEWAY_PORT, new WaitAllStrategy()
                            .withStrategy(Wait.forHttp("/api/task-service/engagements")
                                    .withStartupTimeout(STARTUP_TIMEOUT))
                            .withStrategy(Wait.forHttp("/api/capture-service/captures")
                                    .withStartupTimeout(STARTUP_TIMEOUT))
                            .withStrategy(Wait.forHttp("/api/reminder-service/rappels")
                                    .withStartupTimeout(STARTUP_TIMEOUT))
                            .withStartupTimeout(STARTUP_TIMEOUT))
                    .withExposedService(MAILBOX, MAILBOX_PORT);

    static {
        STACK.start();
    }

    private CaptoStack() {
    }

    /** Only talks to the gateway, as a client would. */
    static RestClient client(String service) {
        return RestClient.create("http://%s:%d/api/%s".formatted(STACK.getServiceHost(GATEWAY, GATEWAY_PORT),
                STACK.getServicePort(GATEWAY, GATEWAY_PORT), service));
    }

    static RestClient mailbox() {
        return RestClient.create("http://%s:%d/api/v1".formatted(STACK.getServiceHost(MAILBOX, MAILBOX_PORT),
                STACK.getServicePort(MAILBOX, MAILBOX_PORT)));
    }
}
