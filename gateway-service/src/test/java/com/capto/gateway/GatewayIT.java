package com.capto.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A local server replaces Keycloak, for its public key, and the services, by echoing the path and the token. */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/application.yml,"
                + "file:../config-service/src/main/resources/configurations/gateway-service.yml",
        "eureka.client.enabled=false"})
class GatewayIT {

    private static final String ISSUER = "http://localhost:8180/realms/capto";
    private static final RSAKey KEY = generateKey();
    private static final HttpServer BACKEND = startBackend();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void registry(DynamicPropertyRegistry properties) {
        String uri = "http://localhost:" + BACKEND.getAddress().getPort();
        properties.add("KEYCLOAK_JWKS_URL", () -> uri + "/keys");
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
    void routesToAnExposedServiceWithoutThePrefixAndWithTheToken() throws JOSEException {
        String token = token(KEY, ISSUER, "capto-api", Duration.ofMinutes(5));

        client(token).get().uri("/api/task-service/engagements?status=OPEN").exchange()
                .expectStatus().isOk()
                .expectBody(String.class).isEqualTo("/engagements?status=OPEN Bearer " + token);
    }

    @Test
    void hidesServicesThatAreNotExposed() throws JOSEException {
        client(token(KEY, ISSUER, "capto-api", Duration.ofMinutes(5)))
                .get().uri("/api/internal-service/anything").exchange().expectStatus().isNotFound();
    }

    @Test
    void refusesARequestWithoutToken() {
        anonymous().get().uri("/api/task-service/engagements").exchange().expectStatus().isUnauthorized();
        anonymous().get().uri("/actuator/health").exchange().expectStatus().isOk();
    }

    @Test
    void refusesATokenThatIsForgedExpiredOrMadeForAnotherApplication() throws JOSEException {
        Duration valid = Duration.ofMinutes(5);
        List<String> tokens = List.of(
                token(generateKey(), ISSUER, "capto-api", valid),
                token(KEY, ISSUER, "capto-api", valid.negated()),
                token(KEY, ISSUER, "another-api", valid),
                token(KEY, "http://localhost:8180/realms/another", "capto-api", valid));

        assertThat(tokens).allSatisfy(token -> client(token).get().uri("/api/task-service/engagements")
                .exchange().expectStatus().isUnauthorized());
    }

    @Test
    void servesTheWebPageWithoutToken() {
        List.of("/", "/icon.svg", "/app/main.js", "/app/style.css", "/webjars/keycloak-js/lib/keycloak.js")
                .forEach(path -> anonymous().get().uri(path).exchange()
                        .expectStatus().isOk()
                        .expectHeader().value("Content-Security-Policy", policy -> assertThat(policy)
                                .contains("script-src 'self'", "connect-src 'self' http://localhost:8180;")));
        anonymous().get().uri("/web-configuration").exchange()
                .expectStatus().isOk()
                .expectBody().json("""
                        {"keycloakUrl": "http://localhost:8180", "realm": "capto", "clientId": "capto-web"}
                        """);
    }

    private WebTestClient anonymous() {
        return WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    private WebTestClient client(String token) {
        return anonymous().mutate().defaultHeaders(headers -> headers.setBearerAuth(token)).build();
    }

    private static String token(RSAKey key, String issuer, String audience, Duration validity) throws JOSEException {
        var claims = new JWTClaimsSet.Builder().subject("mouheb").issuer(issuer).audience(audience)
                .expirationTime(Date.from(Instant.now().plus(validity))).build();
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(key.getKeyID()).build(), claims);
        token.sign(new RSASSASigner(key));
        return token.serialize();
    }

    private static RSAKey generateKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test").generate();
        } catch (JOSEException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static HttpServer startBackend() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                String token = exchange.getRequestHeaders().getFirst(HttpHeaders.AUTHORIZATION);
                answer(exchange, exchange.getRequestURI() + " " + token);
            });
            server.createContext("/keys", exchange -> answer(exchange, new JWKSet(KEY).toString()));
            server.start();
            return server;
        } catch (IOException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static void answer(HttpExchange exchange, String text) throws IOException {
        byte[] body = text.getBytes();
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}
