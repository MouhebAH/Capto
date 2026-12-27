package com.capto.capture.infrastructure.gemini;

import com.capto.capture.application.AnalysisException;
import com.capto.capture.application.ExtractedTask;
import com.capto.capture.domain.Priority;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServiceUnavailable;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withTooManyRequests;

class GeminiAnalyzerTest {

    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final ZoneId TUNIS = ZoneId.of("Africa/Tunis");

    private final JsonMapper json = JsonMapper.builder().build();
    private final RestClient.Builder client = RestClient.builder();
    private final MockRestServiceServer gemini = MockRestServiceServer.bindTo(client).build();
    private final GeminiAnalyzer analyzer = analyzer("test-key");

    @Test
    void sendsTheMessageWithTheDateAndWithoutStorage() {
        gemini.expect(requestTo("https://gemini.test/v1beta/interactions"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "test-key"))
                .andExpect(jsonPath("$.model").value("test-model"))
                .andExpect(jsonPath("$.store").value(false))
                .andExpect(jsonPath("$.input").value("message"))
                .andExpect(jsonPath("$.system_instruction", containsString("Sunday 2026-12-27 11:00")))
                .andExpect(jsonPath("$.response_format.mime_type").value("application/json"))
                .andRespond(withSuccess(answer("{\"tasks\": []}"), MediaType.APPLICATION_JSON));

        assertThat(analyzer.analyze("message", NOW, TUNIS)).isEmpty();
        gemini.verify();
    }

    @Test
    void readsLocalDatesInTheTimeZoneOfTheUser() {
        respondWith("""
                {"tasks": [
                  {"title": " Submit the report ", "due_at": "2026-12-31T23:59", "priority": "HIGH"},
                  {"title": "Present the project", "due_at": "2027-01-06", "priority": "MEDIUM"},
                  {"title": "Join the call", "due_at": "2027-01-06T10:00:00Z", "priority": "LOW"},
                  {"title": "Prepare the slides", "priority": "LOW"},
                  {"title": "Call back", "due_at": "soon"},
                  {"title": " ", "priority": "LOW"}]}
                """);

        assertThat(analyzer.analyze("message", NOW, TUNIS)).containsExactly(
                new ExtractedTask("Submit the report", Instant.parse("2026-12-31T22:59:00Z"), Priority.HIGH),
                new ExtractedTask("Present the project", Instant.parse("2027-01-06T22:59:00Z"), Priority.MEDIUM),
                new ExtractedTask("Join the call", Instant.parse("2027-01-06T10:00:00Z"), Priority.LOW),
                new ExtractedTask("Prepare the slides", null, Priority.LOW),
                new ExtractedTask("Call back", null, Priority.MEDIUM));
    }

    @Test
    void shortensATitleThatDoesNotFitInTheDatabase() {
        respondWith("{\"tasks\": [{\"title\": \"" + "a".repeat(300) + "\", \"priority\": \"LOW\"}]}");

        assertThat(analyzer.analyze("message", NOW, TUNIS).getFirst().title()).hasSize(200);
    }

    @Test
    void failsOnAnHttpError() {
        gemini.expect(requestTo("https://gemini.test/v1beta/interactions")).andRespond(withBadRequest());

        assertFails();
        gemini.verify();
    }

    @Test
    void usesTheNextModelWhenTheFirstIsOverloaded() {
        gemini.expect(jsonPath("$.model").value("test-model")).andRespond(withServiceUnavailable());
        gemini.expect(jsonPath("$.model").value("backup-model"))
                .andRespond(withSuccess(answer("{\"tasks\": []}"), MediaType.APPLICATION_JSON));

        assertThat(analyzer.analyze("message", NOW, TUNIS)).isEmpty();
        gemini.verify();
    }

    @Test
    void failsWhenNoModelIsAvailable() {
        gemini.expect(jsonPath("$.model").value("test-model")).andRespond(withServiceUnavailable());
        gemini.expect(jsonPath("$.model").value("backup-model")).andRespond(withTooManyRequests());

        assertFails();
        gemini.verify();
    }

    @Test
    void failsOnAnAnswerThatIsNotJson() {
        respondWith("Sorry, I cannot help with that.");

        assertFails();
    }

    @Test
    void failsOnAnIncompleteAnswer() {
        gemini.expect(requestTo("https://gemini.test/v1beta/interactions"))
                .andRespond(withSuccess("{\"status\": \"incomplete\", \"steps\": []}", MediaType.APPLICATION_JSON));

        assertFails();
    }

    @Test
    void failsWithoutCallingGeminiWhenTheKeyIsMissing() {
        assertThatThrownBy(() -> analyzer(" ").analyze("message", NOW, TUNIS))
                .isInstanceOf(AnalysisException.class)
                .hasMessageContaining("GEMINI_API_KEY");
    }

    private void assertFails() {
        assertThatThrownBy(() -> analyzer.analyze("message", NOW, TUNIS)).isInstanceOf(AnalysisException.class);
    }

    private void respondWith(String text) {
        gemini.expect(requestTo("https://gemini.test/v1beta/interactions"))
                .andRespond(withSuccess(answer(text), MediaType.APPLICATION_JSON));
    }

    private String answer(String text) {
        return json.writeValueAsString(Map.of("status", "completed", "steps", List.of(
                Map.of("type", "user_input", "content", List.of(Map.of("type", "text", "text", "message"))),
                Map.of("type", "model_output", "content", List.of(Map.of("type", "text", "text", text))))));
    }

    private GeminiAnalyzer analyzer(String apiKey) {
        return new GeminiAnalyzer(client, new GeminiProperties(apiKey, URI.create("https://gemini.test"),
                List.of("test-model", "backup-model"), Duration.ofSeconds(1)), json);
    }
}
