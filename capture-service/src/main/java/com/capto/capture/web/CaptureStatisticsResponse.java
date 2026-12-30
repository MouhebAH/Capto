package com.capto.capture.web;

import com.capto.capture.domain.CaptureStatistics;

import java.time.LocalDate;
import java.util.List;

public record CaptureStatisticsResponse(List<WeekResponse> weeks, SuggestionsResponse suggestions) {

    static CaptureStatisticsResponse from(CaptureStatistics statistics) {
        return new CaptureStatisticsResponse(
                statistics.weeks().stream().map(week -> new WeekResponse(week.start(), week.captures())).toList(),
                new SuggestionsResponse(statistics.suggestions().decided(),
                        statistics.suggestions().acceptedUnchanged()));
    }

    public record WeekResponse(LocalDate start, long captures) {
    }

    public record SuggestionsResponse(long decided, long acceptedUnchanged) {
    }
}
