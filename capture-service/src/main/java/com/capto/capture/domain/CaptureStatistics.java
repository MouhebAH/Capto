package com.capto.capture.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/**
 * How much one user captures, and how often the AI is right.
 *
 * @param weeks oldest first, the last one is the current week
 */
public record CaptureStatistics(List<Week> weeks, SuggestionAccuracy suggestions) {

    private static final int WEEKS = 8;

    public CaptureStatistics {
        weeks = List.copyOf(weeks);
    }

    /** Monday of the first week shown. */
    public static LocalDate firstWeek(LocalDate today) {
        return today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).minusWeeks(WEEKS - 1);
    }

    /** @param capturesPerWeek by Monday, without the weeks that have no capture */
    public static CaptureStatistics of(LocalDate today, Map<LocalDate, Long> capturesPerWeek,
            SuggestionAccuracy suggestions) {
        LocalDate first = firstWeek(today);
        List<Week> weeks = IntStream.range(0, WEEKS)
                .mapToObj(first::plusWeeks)
                .map(monday -> new Week(monday, capturesPerWeek.getOrDefault(monday, 0L)))
                .toList();
        return new CaptureStatistics(weeks, suggestions);
    }

    public record Week(LocalDate start, long captures) {
    }

    /**
     * @param decided           suggestions accepted or rejected by the user
     * @param acceptedUnchanged those accepted without any correction
     */
    public record SuggestionAccuracy(long decided, long acceptedUnchanged) {
    }
}
