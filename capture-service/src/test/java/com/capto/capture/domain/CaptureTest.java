package com.capto.capture.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneId;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CaptureTest {

    private static final Instant NOW = Instant.parse("2026-12-27T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");

    private final Suggestion report = Suggestion.of("Submit the report", DEADLINE, Priority.HIGH, null);
    private final Suggestion slides = Suggestion.of("Prepare the slides", null, Priority.MEDIUM, null);
    private final Capture capture = Capture
            .submit("mouheb", "...", CaptureSource.CHAT, ZoneId.of("Africa/Tunis"), NOW)
            .analyzed(List.of(report, slides), true);

    @Test
    void acceptingOneSuggestionLeavesTheOthersPending() {
        Capture updated = capture.accept(report.id(), " Submit the report ", DEADLINE, Priority.HIGH);

        assertThat(updated.suggestion(report.id()).orElseThrow().status()).isEqualTo(SuggestionStatus.ACCEPTED);
        assertThat(updated.suggestion(report.id()).orElseThrow().edited()).isFalse();
        assertThat(updated.suggestion(slides.id())).contains(slides);
    }

    @Test
    void remembersThatTheUserCorrectedTheSuggestion() {
        Capture updated = capture.accept(slides.id(), "Prepare the slides", DEADLINE, Priority.MEDIUM);

        assertThat(updated.suggestion(slides.id()).orElseThrow().edited()).isTrue();
    }

    @Test
    void aDecisionIsFinal() {
        Capture rejected = capture.reject(report.id());

        assertThatThrownBy(() -> rejected.accept(report.id(), "Submit the report", DEADLINE, Priority.HIGH))
                .isInstanceOf(InvalidTransitionException.class);
        assertThatThrownBy(() -> rejected.reject(report.id())).isInstanceOf(InvalidTransitionException.class);
    }

    @Test
    void isAnalyzedOnlyOnce() {
        assertThatThrownBy(() -> capture.analyzed(List.of(), true)).isInstanceOf(InvalidTransitionException.class);
        assertThatThrownBy(capture::failed).isInstanceOf(InvalidTransitionException.class);
    }
}
