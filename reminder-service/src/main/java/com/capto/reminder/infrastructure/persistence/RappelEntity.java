package com.capto.reminder.infrastructure.persistence;

import com.capto.reminder.domain.Rappel;
import com.capto.reminder.domain.RappelStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "rappel")
class RappelEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "engagement_id", updatable = false)
    private TrackedEngagementEntity engagement;

    @Column(nullable = false, updatable = false)
    private Instant sendAt;

    @Column(nullable = false)
    private Instant nextAttemptAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private RappelStatus status;

    private Instant sentAt;

    protected RappelEntity() {
    }

    RappelEntity(TrackedEngagementEntity engagement, Rappel rappel) {
        this.id = rappel.id();
        this.engagement = engagement;
        this.sendAt = rappel.sendAt();
        update(rappel);
    }

    void update(Rappel rappel) {
        this.nextAttemptAt = rappel.nextAttemptAt();
        this.status = rappel.status();
        this.sentAt = rappel.sentAt();
    }

    UUID getId() {
        return id;
    }

    Rappel toDomain() {
        return new Rappel(id, sendAt, nextAttemptAt, status, sentAt);
    }
}
