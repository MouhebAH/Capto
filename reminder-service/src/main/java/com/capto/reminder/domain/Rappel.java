package com.capto.reminder.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * An email to send before a deadline.
 *
 * @param nextAttemptAt later than {@code sendAt} when the mail server refused the email
 */
public record Rappel(UUID id, Instant sendAt, Instant nextAttemptAt, RappelStatus status, Instant sentAt) {

    static Rappel plan(Instant sendAt) {
        return new Rappel(UUID.randomUUID(), sendAt, sendAt, RappelStatus.PLANNED, null);
    }

    boolean isPlanned() {
        return status == RappelStatus.PLANNED;
    }

    boolean isDue(Instant now) {
        return isPlanned() && !nextAttemptAt.isAfter(now);
    }

    Rappel sent(Instant now) {
        return new Rappel(id, sendAt, nextAttemptAt, RappelStatus.SENT, now);
    }

    Rappel postponed(Instant nextAttempt) {
        return new Rappel(id, sendAt, nextAttempt, status, null);
    }

    Rappel closed(RappelStatus finalStatus) {
        return new Rappel(id, sendAt, nextAttemptAt, finalStatus, null);
    }
}
