package com.capto.capture.domain;

import com.capto.capture.domain.CaptureStatistics.SuggestionAccuracy;
import com.capto.capture.domain.CaptureStatistics.Week;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class CaptureStatisticsTest {

    private static final LocalDate MONDAY = LocalDate.parse("2026-12-28");
    private static final SuggestionAccuracy NO_SUGGESTION = new SuggestionAccuracy(0, 0);

    @ParameterizedTest
    @ValueSource(strings = {"2026-12-28", "2026-12-30", "2027-01-03"})
    void aWeekGoesFromMondayToSunday(LocalDate today) {
        assertThat(CaptureStatistics.firstWeek(today)).isEqualTo("2026-11-09");
        assertThat(CaptureStatistics.of(today, Map.of(), NO_SUGGESTION).weeks().getLast())
                .isEqualTo(new Week(MONDAY, 0));
    }

    @Test
    void showsTheWeeksWithoutCapture() {
        var statistics = CaptureStatistics.of(MONDAY, Map.of(MONDAY, 3L, MONDAY.minusWeeks(2), 1L), NO_SUGGESTION);

        assertThat(statistics.weeks()).hasSize(8).endsWith(
                new Week(MONDAY.minusWeeks(2), 1), new Week(MONDAY.minusWeeks(1), 0), new Week(MONDAY, 3));
    }
}
