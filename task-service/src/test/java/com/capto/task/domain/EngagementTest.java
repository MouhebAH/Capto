package com.capto.task.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EngagementTest {

    private static final Instant NOW = Instant.parse("2026-12-26T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T22:59:00Z");

    private final Engagement engagement =
            Engagement.open(UUID.randomUUID(), "mouheb", "  Submit the report ", DEADLINE, Priority.HIGH, NOW);

    @Test
    void startsOpenWithATrimmedTitle() {
        assertThat(engagement.title()).isEqualTo("Submit the report");
        assertThat(engagement.status()).isEqualTo(EngagementStatus.OPEN);
        assertThat(engagement.completedAt()).isNull();
    }

    @Test
    void rejectsABlankTitle() {
        assertThatIllegalArgumentException().isThrownBy(
                () -> Engagement.open(UUID.randomUUID(), "mouheb", " ", DEADLINE, Priority.LOW, NOW));
    }

    @Test
    void completingTwiceKeepsTheFirstCompletionDate() {
        Engagement done = engagement.complete(NOW).complete(NOW.plusSeconds(60));

        assertThat(done.status()).isEqualTo(EngagementStatus.DONE);
        assertThat(done.completedAt()).isEqualTo(NOW);
    }

    @Test
    void cannotBeEditedOnceCompleted() {
        Engagement done = engagement.complete(NOW);

        assertThatThrownBy(() -> done.edit("Other", DEADLINE, Priority.LOW))
                .isInstanceOf(EngagementCompletedException.class);
    }

    @Test
    void canBeEditedAgainAfterReopening() {
        Engagement edited = engagement.complete(NOW).reopen().edit("Other", DEADLINE, Priority.LOW);

        assertThat(edited.id()).isEqualTo(engagement.id());
        assertThat(edited.title()).isEqualTo("Other");
        assertThat(edited.status()).isEqualTo(EngagementStatus.OPEN);
        assertThat(edited.completedAt()).isNull();
    }
}
