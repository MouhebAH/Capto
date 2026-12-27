package com.capto.task.web;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;

import java.time.Instant;
import java.util.UUID;

public record EngagementResponse(
        UUID id,
        String title,
        Instant dueAt,
        Priority priority,
        EngagementStatus status,
        Instant createdAt,
        Instant completedAt) {

    static EngagementResponse from(Engagement engagement) {
        return new EngagementResponse(engagement.id(), engagement.title(), engagement.dueAt(),
                engagement.priority(), engagement.status(), engagement.createdAt(), engagement.completedAt());
    }
}
