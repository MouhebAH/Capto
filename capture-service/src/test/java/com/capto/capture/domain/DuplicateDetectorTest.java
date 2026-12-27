package com.capto.capture.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DuplicateDetectorTest {

    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");

    private final ExistingEngagement report =
            new ExistingEngagement(UUID.randomUUID(), "Déposer le rapport sur Classroom", DEADLINE);

    @ParameterizedTest
    @ValueSource(strings = {
            "Déposer le rapport sur Classroom",
            "deposer le RAPPORT, sur classroom !",
            "Déposer le rapport"})
    void recognizesTheSameTaskWrittenDifferently(String title) {
        assertThat(DuplicateDetector.find(title, DEADLINE.minus(Duration.ofHours(5)), List.of(report)))
                .contains(report.id());
    }

    @Test
    void ignoresAnotherTaskWithTheSameDeadline() {
        assertThat(DuplicateDetector.find("Appeler le dentiste", DEADLINE, List.of(report))).isEmpty();
    }

    @Test
    void ignoresTheSameTitleOnAnotherDate() {
        assertThat(DuplicateDetector.find(report.title(), DEADLINE.plus(Duration.ofDays(7)), List.of(report)))
                .isEmpty();
    }

    @Test
    void cannotCompareATaskWithoutDeadline() {
        assertThat(DuplicateDetector.find(report.title(), null, List.of(report))).isEmpty();
    }
}
