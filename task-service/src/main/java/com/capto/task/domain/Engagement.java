package com.capto.task.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Something the user has to do before a deadline. Immutable: each change returns a new instance. */
public record Engagement(
        UUID id,
        String ownerId,
        String title,
        Instant dueAt,
        Priority priority,
        EngagementStatus status,
        Instant createdAt,
        Instant completedAt) {

    public Engagement {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ownerId, "ownerId");
        Objects.requireNonNull(dueAt, "dueAt");
        Objects.requireNonNull(priority, "priority");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(createdAt, "createdAt");
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("title must not be blank");
        }
        if ((status == EngagementStatus.DONE) != (completedAt != null)) {
            throw new IllegalArgumentException("completedAt must be set only when the engagement is done");
        }
        title = title.strip();
    }

    public static Engagement open(UUID id, String ownerId, String title, Instant dueAt, Priority priority,
            Instant now) {
        return new Engagement(id, ownerId, title, dueAt, priority, EngagementStatus.OPEN, now, null);
    }

    public Engagement edit(String newTitle, Instant newDueAt, Priority newPriority) {
        if (status == EngagementStatus.DONE) {
            throw new EngagementCompletedException(id);
        }
        return new Engagement(id, ownerId, newTitle, newDueAt, newPriority, status, createdAt, null);
    }

    /** Completing twice keeps the first completion date, which tells whether the deadline was met. */
    public Engagement complete(Instant now) {
        if (status == EngagementStatus.DONE) {
            return this;
        }
        return new Engagement(id, ownerId, title, dueAt, priority, EngagementStatus.DONE, createdAt, now);
    }

    public Engagement reopen() {
        return new Engagement(id, ownerId, title, dueAt, priority, EngagementStatus.OPEN, createdAt, null);
    }
}
