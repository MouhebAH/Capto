package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;
import com.capto.task.domain.Punctuality;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@Service
@Transactional
public class EngagementService {

    private final EngagementRepository repository;
    private final EngagementEvents events;
    private final Clock clock;

    public EngagementService(EngagementRepository repository, EngagementEvents events, Clock clock) {
        this.repository = repository;
        this.events = events;
        this.clock = clock;
    }

    /** Creating the same id again returns the stored engagement, so a client can safely retry. */
    public Engagement create(User user, UUID id, String title, Instant dueAt, Priority priority) {
        return repository.find(id, user.id()).orElseGet(() -> {
            Engagement created = repository.add(
                    Engagement.open(id, user.id(), title, dueAt, priority, clock.instant()));
            events.confirmed(created, user);
            return created;
        });
    }

    @Transactional(readOnly = true)
    public Engagement get(String ownerId, UUID id) {
        return repository.find(id, ownerId).orElseThrow(() -> new EngagementNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public PageResult<Engagement> list(String ownerId, EngagementStatus status, int page, int size) {
        return repository.findAll(ownerId, status, page, size);
    }

    @Transactional(readOnly = true)
    public Punctuality punctuality(String ownerId) {
        return repository.measurePunctuality(ownerId, clock.instant());
    }

    public Engagement edit(User user, UUID id, String title, Instant dueAt, Priority priority) {
        return confirm(user, get(user.id(), id).edit(title, dueAt, priority));
    }

    public Engagement complete(String ownerId, UUID id) {
        Engagement completed = repository.update(get(ownerId, id).complete(clock.instant()));
        events.closed(id);
        return completed;
    }

    public Engagement reopen(User user, UUID id) {
        return confirm(user, get(user.id(), id).reopen());
    }

    public void delete(String ownerId, UUID id) {
        if (!repository.delete(id, ownerId)) {
            throw new EngagementNotFoundException(id);
        }
        events.closed(id);
    }

    private Engagement confirm(User user, Engagement engagement) {
        Engagement updated = repository.update(engagement);
        events.confirmed(updated, user);
        return updated;
    }
}
