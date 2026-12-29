package com.capto.reminder.infrastructure.persistence;

import com.capto.reminder.domain.Rappel;
import com.capto.reminder.domain.TrackedEngagement;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Entity
@Table(name = "tracked_engagement")
class TrackedEngagementEntity {

    @Id
    private UUID engagementId;

    @Column(length = 200)
    private String title;

    private Instant dueAt;

    @Column(nullable = false)
    private boolean open;

    @Column(nullable = false)
    private long revision;

    @OneToMany(mappedBy = "engagement", cascade = CascadeType.ALL)
    private List<RappelEntity> rappels = new ArrayList<>();

    @Version
    private Integer version;

    protected TrackedEngagementEntity() {
    }

    TrackedEngagementEntity(TrackedEngagement engagement) {
        this.engagementId = engagement.engagementId();
        update(engagement);
    }

    /** Reminders are never removed, so only additions and changes are handled. */
    void update(TrackedEngagement engagement) {
        this.title = engagement.title();
        this.dueAt = engagement.dueAt();
        this.open = engagement.open();
        this.revision = engagement.revision();
        Map<UUID, RappelEntity> stored = rappels.stream()
                .collect(Collectors.toMap(RappelEntity::getId, Function.identity()));
        for (Rappel rappel : engagement.rappels()) {
            RappelEntity entity = stored.get(rappel.id());
            if (entity == null) {
                rappels.add(new RappelEntity(this, rappel));
            } else {
                entity.update(rappel);
            }
        }
    }

    TrackedEngagement toDomain() {
        return new TrackedEngagement(engagementId, title, dueAt, open, revision,
                rappels.stream().map(RappelEntity::toDomain).toList());
    }
}
