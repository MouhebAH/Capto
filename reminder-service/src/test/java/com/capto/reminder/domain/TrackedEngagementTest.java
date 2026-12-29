package com.capto.reminder.domain;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static com.capto.reminder.domain.RappelStatus.CANCELLED;
import static com.capto.reminder.domain.RappelStatus.MISSED;
import static com.capto.reminder.domain.RappelStatus.PLANNED;
import static com.capto.reminder.domain.RappelStatus.SENT;
import static org.assertj.core.api.Assertions.assertThat;

class TrackedEngagementTest {

    private static final Owner OWNER = new Owner("mouheb", "mouheb@capto.test");
    private static final Instant NOW = Instant.parse("2026-12-28T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T23:00:00Z");
    private static final Instant DAY_BEFORE = DEADLINE.minus(Duration.ofDays(1));
    private static final Instant TWO_HOURS_BEFORE = DEADLINE.minus(Duration.ofHours(2));
    private static final List<Duration> DELAYS = List.of(Duration.ofHours(2), Duration.ofDays(1));

    private final TrackedEngagement engagement =
            TrackedEngagement.unknown(UUID.randomUUID())
                    .confirmed(OWNER, "Submit the report", DEADLINE, 1, DELAYS, NOW);

    @Test
    void plansOneReminderPerDelay() {
        assertThat(engagement.rappels()).extracting(Rappel::sendAt).containsExactly(DAY_BEFORE, TWO_HOURS_BEFORE);
        assertThat(statuses(engagement)).containsOnly(PLANNED);
    }

    @Test
    void skipsTheRemindersWhoseTimeHasPassed() {
        TrackedEngagement urgent = TrackedEngagement.unknown(UUID.randomUUID())
                .confirmed(OWNER, "Submit the report", NOW.plus(Duration.ofHours(5)), 1, DELAYS, NOW);

        assertThat(urgent.rappels()).extracting(Rappel::sendAt).containsExactly(NOW.plus(Duration.ofHours(3)));
    }

    @Test
    void ignoresAnEventReceivedTwiceOrLate() {
        TrackedEngagement closed = engagement.closed(5);

        assertThat(engagement.confirmed(OWNER, "Submit the report", DEADLINE, 1, DELAYS, NOW)).isEqualTo(engagement);
        assertThat(closed.confirmed(OWNER, "Submit the report", DEADLINE, 4, DELAYS, NOW)).isEqualTo(closed);
    }

    @Test
    void aNewDeadlineReplacesThePlannedReminders() {
        TrackedEngagement moved = engagement.confirmed(OWNER, "Submit the report", DEADLINE.plus(Duration.ofDays(7)),
                2, DELAYS, NOW);

        assertThat(statuses(moved)).containsExactly(CANCELLED, CANCELLED, PLANNED, PLANNED);
    }

    @Test
    void aNewTitleKeepsTheReminders() {
        TrackedEngagement renamed = engagement.confirmed(OWNER, "Submit it", DEADLINE, 2, DELAYS, NOW);

        assertThat(renamed.title()).isEqualTo("Submit it");
        assertThat(renamed.rappels()).isEqualTo(engagement.rappels());
    }

    @Test
    void closingCancelsWhatIsNotSentYet() {
        TrackedEngagement closed = engagement.reminded(DAY_BEFORE).closed(2);

        assertThat(statuses(closed)).containsExactly(SENT, CANCELLED);
    }

    @Test
    void reopeningDoesNotRepeatASentReminder() {
        TrackedEngagement reopened = engagement.reminded(DAY_BEFORE).closed(2)
                .confirmed(OWNER, "Submit the report", DEADLINE, 3, DELAYS, DAY_BEFORE.plusSeconds(60));

        assertThat(statuses(reopened)).containsExactly(SENT, CANCELLED, PLANNED);
        assertThat(reopened.rappels().getLast().sendAt()).isEqualTo(TWO_HOURS_BEFORE);
    }

    @Test
    void oneEmailCoversAllTheRemindersThatAreLate() {
        assertThat(engagement.hasDueRappel(DAY_BEFORE.minusSeconds(1))).isFalse();
        assertThat(engagement.hasDueRappel(TWO_HOURS_BEFORE)).isTrue();
        assertThat(statuses(engagement.reminded(TWO_HOURS_BEFORE))).containsExactly(SENT, SENT);
    }

    @Test
    void waitsBeforeTryingAgain() {
        TrackedEngagement postponed = engagement.postponed(DAY_BEFORE, Duration.ofMinutes(5));

        assertThat(postponed.hasDueRappel(DAY_BEFORE.plusSeconds(299))).isFalse();
        assertThat(postponed.hasDueRappel(DAY_BEFORE.plusSeconds(300))).isTrue();
    }

    @Test
    void isMissedOnceTheDeadlineHasPassed() {
        assertThat(engagement.isOverdue(DEADLINE)).isTrue();
        assertThat(statuses(engagement.missed(DEADLINE))).containsOnly(MISSED);
    }

    private static List<RappelStatus> statuses(TrackedEngagement engagement) {
        return engagement.rappels().stream().map(Rappel::status).toList();
    }
}
