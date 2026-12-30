package com.capto.capture.infrastructure.persistence;

import com.capto.capture.application.StatisticsRepository;
import com.capto.capture.domain.CaptureStatistics.SuggestionAccuracy;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.Map;

/** Counts in SQL, so the captures are not loaded in memory. */
@Repository
class JdbcStatisticsRepository implements StatisticsRepository {

    private final JdbcClient jdbc;

    JdbcStatisticsRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Map<LocalDate, Long> countCapturesPerWeek(String ownerId, LocalDate since, ZoneId timeZone) {
        OffsetDateTime start = since.atStartOfDay(timeZone).toInstant().atOffset(ZoneOffset.UTC);
        Map<LocalDate, Long> captures = new HashMap<>();
        jdbc.sql("""
                        SELECT date_trunc('week', created_at AT TIME ZONE :timeZone)::date AS week, count(*) AS captures
                        FROM capture
                        WHERE owner_id = :ownerId AND created_at >= :start
                        GROUP BY week
                        """)
                .param("timeZone", timeZone.getId())
                .param("ownerId", ownerId)
                .param("start", start)
                .query(row -> {
                    captures.put(row.getObject("week", LocalDate.class), row.getLong("captures"));
                });
        return captures;
    }

    @Override
    public SuggestionAccuracy measureSuggestions(String ownerId) {
        return jdbc.sql("""
                        SELECT count(*) AS decided,
                               count(*) FILTER (WHERE s.status = 'ACCEPTED' AND NOT s.edited) AS accepted_unchanged
                        FROM suggestion s JOIN capture c ON c.id = s.capture_id
                        WHERE c.owner_id = :ownerId AND s.status <> 'PENDING'
                        """)
                .param("ownerId", ownerId)
                .query(SuggestionAccuracy.class)
                .single();
    }
}
