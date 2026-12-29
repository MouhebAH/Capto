package com.capto.reminder.web;

import com.capto.reminder.application.PlannedReminder;
import com.capto.reminder.domain.RappelStatus;

import java.time.Instant;
import java.util.UUID;

public record RappelResponse(
        UUID id,
        UUID engagementId,
        String title,
        Instant dueAt,
        Instant sendAt,
        RappelStatus status,
        Instant sentAt) {

    static RappelResponse from(PlannedReminder reminder) {
        return new RappelResponse(reminder.id(), reminder.engagementId(), reminder.title(), reminder.dueAt(),
                reminder.sendAt(), reminder.status(), reminder.sentAt());
    }
}
