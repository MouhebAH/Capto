package com.capto.reminder.application;

import com.capto.reminder.domain.RappelStatus;

import java.time.Instant;
import java.util.UUID;

/** A reminder with the engagement it is about, for display. */
public record PlannedReminder(
        UUID id,
        UUID engagementId,
        String title,
        Instant dueAt,
        Instant sendAt,
        RappelStatus status,
        Instant sentAt) {
}
