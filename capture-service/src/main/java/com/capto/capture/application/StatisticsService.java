package com.capto.capture.application;

import com.capto.capture.domain.CaptureStatistics;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class StatisticsService {

    private final StatisticsRepository statistics;
    private final Clock clock;

    public StatisticsService(StatisticsRepository statistics, Clock clock) {
        this.statistics = statistics;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public CaptureStatistics of(String ownerId, ZoneId timeZone) {
        LocalDate today = LocalDate.ofInstant(clock.instant(), timeZone);
        return CaptureStatistics.of(today,
                statistics.countCapturesPerWeek(ownerId, CaptureStatistics.firstWeek(today), timeZone),
                statistics.measureSuggestions(ownerId));
    }
}
