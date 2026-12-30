package com.capto.capture;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.capto.capture.SignedInUser.MOUHEB;
import static com.capto.capture.SignedInUser.as;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.matchingJsonPath;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.serverError;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static java.time.temporal.TemporalAdjusters.previousOrSame;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Uses a real PostgreSQL. Gemini and task-service are simulated over HTTP. */
@SpringBootTest(properties = {
        "spring.cloud.config.enabled=false",
        "CONFIG_SOURCE=file:../config-service/src/main/resources/configurations/",
        "eureka.client.enabled=false",
        "capto.gemini.api-key=test-key",
        "capto.gemini.models=test-model"})
@AutoConfigureMockMvc
@Import(SignedInUser.class)
@Testcontainers
class CaptureApiIT {

    private static final String EXISTING = "11111111-1111-1111-1111-111111111111";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:17-alpine");

    @RegisterExtension
    static final WireMockExtension REMOTE =
            WireMockExtension.newInstance().options(wireMockConfig().dynamicPort()).build();

    @Autowired
    private MockMvc mvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private JsonMapper json;

    @DynamicPropertySource
    static void remoteServices(DynamicPropertyRegistry properties) {
        properties.add("capto.gemini.base-url", REMOTE::baseUrl);
        properties.add("spring.cloud.discovery.client.simple.instances.task-service[0].uri", REMOTE::baseUrl);
    }

    @BeforeEach
    void setUp() {
        jdbc.update("DELETE FROM capture");
        geminiAnswers("""
                {"tasks": [
                  {"title": "Submit the report", "due_at": "2026-12-31T23:59", "priority": "HIGH"},
                  {"title": "Prepare the slides", "priority": "MEDIUM"}]}
                """);
        REMOTE.stubFor(get(urlPathEqualTo("/engagements")).withQueryParam("status", equalTo("OPEN"))
                .willReturn(okJson("""
                        {"items": [{"id": "%s", "title": "Submit report", "dueAt": "2026-12-31T20:00:00Z"}],
                         "page": 0, "size": 100, "total": 1}
                        """.formatted(EXISTING))));
        REMOTE.stubFor(post(urlEqualTo("/engagements")).willReturn(okJson("{}").withStatus(201)));
    }

    @Test
    void storesTheSuggestionsAndTheirPossibleDuplicates() throws Exception {
        String id = submit().get("id").asString();

        JsonNode capture = call(200, "GET", "/captures/" + id, null);

        assertThat(capture.get("status").asString()).isEqualTo("ANALYZED");
        assertThat(capture.get("duplicatesChecked").asBoolean()).isTrue();
        JsonNode report = capture.get("suggestions").get(0);
        assertThat(report.get("dueAt").asString()).isEqualTo("2026-12-31T22:59:00Z");
        assertThat(report.get("duplicateOf").asString()).isEqualTo(EXISTING);
        JsonNode slides = capture.get("suggestions").get(1);
        assertThat(slides.get("dueAt").isNull()).isTrue();
        assertThat(slides.get("duplicateOf").isNull()).isTrue();
    }

    @Test
    void acceptingCreatesTheEngagementOnce() throws Exception {
        JsonNode capture = submit();
        String slides = capture.get("suggestions").get(1).get("id").asString();
        String accept = "/captures/%s/suggestions/%s/accept".formatted(capture.get("id").asString(), slides);
        String body = """
                {"title": "Prepare the slides", "dueAt": "2027-01-05T18:00:00Z", "priority": "MEDIUM"}
                """;

        call(200, "POST", accept, body);
        call(409, "POST", accept, body);

        JsonNode stored = call(200, "GET", "/captures/" + capture.get("id").asString(), null);
        assertThat(stored.get("suggestions").get(0).get("status").asString()).isEqualTo("PENDING");
        assertThat(stored.get("suggestions").get(1).get("status").asString()).isEqualTo("ACCEPTED");
        assertThat(stored.get("suggestions").get(1).get("edited").asBoolean()).isTrue();
        REMOTE.verify(1, postRequestedFor(urlEqualTo("/engagements"))
                .withRequestBody(matchingJsonPath("$.id", equalTo(slides)))
                .withRequestBody(matchingJsonPath("$.dueAt", equalTo("2027-01-05T18:00:00Z"))));
    }

    @Test
    void theSuggestionCanBeAcceptedLaterWhenTaskServiceFails() throws Exception {
        JsonNode capture = submit();
        String suggestion = capture.get("suggestions").get(0).get("id").asString();
        String accept = "/captures/%s/suggestions/%s/accept".formatted(capture.get("id").asString(), suggestion);
        String body = """
                {"title": "Submit the report", "dueAt": "2026-12-31T22:59:00Z", "priority": "HIGH"}
                """;
        REMOTE.stubFor(post(urlEqualTo("/engagements")).willReturn(serverError()));
        call(503, "POST", accept, body);

        REMOTE.stubFor(post(urlEqualTo("/engagements")).willReturn(okJson("{}").withStatus(201)));
        JsonNode accepted = call(200, "POST", accept, body).get("suggestions").get(0);

        assertThat(accepted.get("status").asString()).isEqualTo("ACCEPTED");
        assertThat(accepted.get("edited").asBoolean()).isFalse();
    }

    @Test
    void aFailedAnalysisCanBeRetried() throws Exception {
        REMOTE.stubFor(post(urlEqualTo("/v1beta/interactions")).willReturn(serverError()));
        JsonNode failed = submit();
        assertThat(failed.get("status").asString()).isEqualTo("FAILED");

        geminiAnswers("{\"tasks\": [{\"title\": \"Submit the report\", \"priority\": \"HIGH\"}]}");
        JsonNode retried = call(200, "POST", "/captures/" + failed.get("id").asString() + "/analysis", null);

        assertThat(retried.get("status").asString()).isEqualTo("ANALYZED");
        assertThat(retried.get("suggestions")).hasSize(1);
    }

    @Test
    void listsAndDeletesCaptures() throws Exception {
        submit();
        String latest = submit().get("id").asString();

        JsonNode page = call(200, "GET", "/captures?size=1", null);
        assertThat(page.get("total").asInt()).isEqualTo(2);
        assertThat(page.get("items").get(0).get("id").asString()).isEqualTo(latest);
        assertThat(page.get("items").get(0).get("suggestions")).hasSize(2);

        mvc.perform(delete("/captures/{id}", latest)).andExpect(status().isNoContent());
        call(404, "GET", "/captures/" + latest, null);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM suggestion WHERE capture_id = ?", Integer.class,
                UUID.fromString(latest))).isZero();
    }

    @Test
    void callsTaskServiceWithTheTokenOfTheUser() throws Exception {
        submit();

        REMOTE.verify(getRequestedFor(urlPathEqualTo("/engagements"))
                .withHeader(HttpHeaders.AUTHORIZATION, equalTo("Bearer token")));
        REMOTE.verify(postRequestedFor(urlEqualTo("/v1beta/interactions"))
                .withoutHeader(HttpHeaders.AUTHORIZATION));
    }

    @Test
    void measuresTheCapturesAndTheSuggestionsOfEachUser() throws Exception {
        JsonNode capture = submit();
        String suggestions = "/captures/" + capture.get("id").asString() + "/suggestions/";
        String report = capture.get("suggestions").get(0).get("id").asString();
        String slides = capture.get("suggestions").get(1).get("id").asString();
        assertThat(call(200, "GET", "/statistics", null).get("suggestions").get("decided").asInt()).isZero();

        call(200, "POST", suggestions + report + "/accept", """
                {"title": "Submit the report", "dueAt": "2026-12-31T22:59:00Z", "priority": "HIGH"}
                """);
        call(200, "POST", suggestions + slides + "/accept", """
                {"title": "Prepare the slides", "dueAt": "2027-01-05T18:00:00Z", "priority": "MEDIUM"}
                """);
        JsonNode other = submit();
        call(200, "POST", "/captures/%s/suggestions/%s/reject".formatted(other.get("id").asString(),
                other.get("suggestions").get(0).get("id").asString()), null);

        JsonNode statistics = call(200, "GET", "/statistics?timeZone=Europe/Paris", null);
        assertThat(statistics.get("suggestions").get("decided").asInt()).isEqualTo(3);
        assertThat(statistics.get("suggestions").get("acceptedUnchanged").asInt()).isEqualTo(1);
        assertThat(statistics.get("weeks")).hasSize(8);
        assertThat(statistics.get("weeks").get(7).get("captures").asInt()).isEqualTo(2);
        assertThat(call("sarra", 200, "GET", "/statistics", null).get("weeks").get(7).get("captures").asInt())
                .isZero();
        call(400, "GET", "/statistics?timeZone=Nowhere", null);
    }

    @Test
    void startsTheWeeksOnMondayInTheTimeZoneOfTheUser() throws Exception {
        submit();
        LocalDate monday = LocalDate.now(ZoneId.of("Africa/Tunis")).with(previousOrSame(DayOfWeek.MONDAY));
        jdbc.update("UPDATE capture SET created_at = ?::timestamptz", monday.minusDays(1) + "T23:30:00Z");

        assertThat(lastWeek("Africa/Tunis")).isEqualTo(1);
        assertThat(lastWeek("UTC")).isZero();
    }

    private int lastWeek(String timeZone) throws Exception {
        return call(200, "GET", "/statistics?timeZone=" + timeZone, null)
                .get("weeks").get(7).get("captures").asInt();
    }

    @Test
    void hidesTheCapturesOfAnotherUser() throws Exception {
        JsonNode capture = submit();
        String uri = "/captures/" + capture.get("id").asString();
        String suggestion = uri + "/suggestions/" + capture.get("suggestions").get(0).get("id").asString();
        String accept = """
                {"title": "Stolen", "dueAt": "2026-12-31T22:59:00Z", "priority": "HIGH"}
                """;

        assertThat(call("sarra", 200, "GET", "/captures", null).get("total").asInt()).isZero();
        call("sarra", 404, "GET", uri, null);
        call("sarra", 404, "POST", uri + "/analysis", null);
        call("sarra", 404, "POST", suggestion + "/accept", accept);
        call("sarra", 404, "POST", suggestion + "/reject", null);
        call("sarra", 404, "DELETE", uri, null);

        assertThat(call(200, "GET", uri, null)).isEqualTo(capture);
        REMOTE.verify(0, postRequestedFor(urlEqualTo("/engagements")));
    }

    @Test
    void refusesARequestWithoutToken() throws Exception {
        mvc.perform(request(HttpMethod.GET, "/captures").with(anonymous())).andExpect(status().isUnauthorized());
        mvc.perform(request(HttpMethod.GET, "/actuator/health").with(anonymous())).andExpect(status().isOk());
    }

    private JsonNode submit() throws Exception {
        return call(201, "POST", "/captures", """
                {"text": "The report is due on 31 December. Prepare the slides.", "source": "ANNOUNCEMENT"}
                """);
    }

    private JsonNode call(int expectedStatus, String method, String uri, String body) throws Exception {
        return call(MOUHEB, expectedStatus, method, uri, body);
    }

    private JsonNode call(String user, int expectedStatus, String method, String uri, String body) throws Exception {
        MockHttpServletRequestBuilder builder = request(HttpMethod.valueOf(method), uri).with(as(user));
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        String response = mvc.perform(builder).andExpect(status().is(expectedStatus))
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response);
    }

    private void geminiAnswers(String text) {
        REMOTE.stubFor(post(urlEqualTo("/v1beta/interactions")).willReturn(okJson(json.writeValueAsString(
                Map.of("status", "completed", "steps", List.of(Map.of("type", "model_output",
                        "content", List.of(Map.of("type", "text", "text", text)))))))));
    }
}
