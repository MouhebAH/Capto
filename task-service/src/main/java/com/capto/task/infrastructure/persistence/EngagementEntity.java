package com.capto.task.infrastructure.persistence;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "engagement")
class EngagementEntity {

    @Id
    private UUID id;

    @Column(nullable = false, updatable = false)
    private String ownerId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false)
    private Instant dueAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private EngagementStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant completedAt;

    @Version
    private Integer version;

    protected EngagementEntity() {
    }

    EngagementEntity(Engagement engagement) {
        this.id = engagement.id();
        this.ownerId = engagement.ownerId();
        this.createdAt = engagement.createdAt();
        update(engagement);
    }

    void update(Engagement engagement) {
        this.title = engagement.title();
        this.dueAt = engagement.dueAt();
        this.priority = engagement.priority();
        this.status = engagement.status();
        this.completedAt = engagement.completedAt();
    }

    Engagement toDomain() {
        return new Engagement(id, ownerId, title, dueAt, priority, status, createdAt, completedAt);
    }
}
