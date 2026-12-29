package com.capto.reminder.application;

import com.capto.reminder.domain.Owner;
import com.capto.reminder.domain.Rappel;
import com.capto.reminder.domain.RappelStatus;
import com.capto.reminder.domain.TrackedEngagement;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class ReminderServiceTest {

    private static final Owner OWNER = new Owner("mouheb", "mouheb@capto.test");
    private static final Instant PLANNED_AT = Instant.parse("2026-12-28T10:00:00Z");
    private static final Instant DEADLINE = Instant.parse("2026-12-31T23:00:00Z");
    private static final Instant SEND_AT = DEADLINE.minus(Duration.ofHours(2));
    private static final List<Duration> DELAYS = List.of(Duration.ofHours(2));

    private final TrackedEngagementRepository engagements = Mockito.mock();
    private final ReminderSender sender = Mockito.mock();
    private final TrackedEngagement engagement =
            TrackedEngagement.unknown(UUID.randomUUID())
                    .confirmed(OWNER, "Submit", DEADLINE, 1, DELAYS, PLANNED_AT);

    @BeforeEach
    void oneEngagementIsDue() {
        given(engagements.findNextDueForUpdate(any())).willReturn(Optional.of(engagement));
    }

    @Test
    void recordsTheReminderOnceSent() {
        assertThat(serviceAt(SEND_AT).sendNextDue()).isTrue();

        verify(sender).send("mouheb@capto.test", "Submit", DEADLINE);
        assertThat(savedRappel()).satisfies(rappel -> {
            assertThat(rappel.status()).isEqualTo(RappelStatus.SENT);
            assertThat(rappel.sentAt()).isEqualTo(SEND_AT);
        });
    }

    @Test
    void triesAgainLaterWhenTheMailServerFails() {
        willThrow(new ReminderNotSentException(null)).given(sender).send(any(), any(), any());

        serviceAt(SEND_AT).sendNextDue();

        assertThat(savedRappel()).satisfies(rappel -> {
            assertThat(rappel.status()).isEqualTo(RappelStatus.PLANNED);
            assertThat(rappel.nextAttemptAt()).isEqualTo(SEND_AT.plus(Duration.ofMinutes(5)));
        });
    }

    @Test
    void sendsNothingAfterTheDeadline() {
        serviceAt(DEADLINE).sendNextDue();

        verifyNoInteractions(sender);
        assertThat(savedRappel().status()).isEqualTo(RappelStatus.MISSED);
    }

    @Test
    void sendsNothingWhenAnotherInstanceJustDid() {
        given(engagements.findNextDueForUpdate(any())).willReturn(Optional.of(engagement.reminded(SEND_AT)));

        serviceAt(SEND_AT).sendNextDue();

        verifyNoInteractions(sender);
    }

    @Test
    void stopsWhenNothingIsDue() {
        given(engagements.findNextDueForUpdate(any())).willReturn(Optional.empty());

        assertThat(serviceAt(SEND_AT).sendNextDue()).isFalse();
    }

    private Rappel savedRappel() {
        ArgumentCaptor<TrackedEngagement> saved = ArgumentCaptor.captor();
        verify(engagements).save(saved.capture());
        return saved.getValue().rappels().getFirst();
    }

    private ReminderService serviceAt(Instant now) {
        return new ReminderService(engagements, sender, new ReminderProperties(DELAYS, Duration.ofMinutes(5),
                ZoneId.of("Africa/Tunis"), "from@capto.test"), Clock.fixed(now, ZoneOffset.UTC));
    }
}
