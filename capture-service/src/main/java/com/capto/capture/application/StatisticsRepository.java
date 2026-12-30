package com.capto.capture.application;

import com.capto.capture.domain.CaptureStatistics.SuggestionAccuracy;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

public interface StatisticsRepository {

    /** Captures of each week that has some, by its Monday. Weeks start at midnight in the given zone. */
    Map<LocalDate, Long> countCapturesPerWeek(String ownerId, LocalDate since, ZoneId timeZone);

    SuggestionAccuracy measureSuggestions(String ownerId);
}
