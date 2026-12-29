package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;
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
    public Engagement create(UUID id, String title, Instant dueAt, Priority priority) {
        return repository.findById(id)
                .orElseGet(() -> confirm(Engagement.open(id, title, dueAt, priority, clock.instant())));
    }

    @Transactional(readOnly = true)
    public Engagement get(UUID id) {
        return repository.findById(id).orElseThrow(() -> new EngagementNotFoundException(id));
    }

    @Transactional(readOnly = true)
    public PageResult<Engagement> list(EngagementStatus status, int page, int size) {
        return repository.findAll(status, page, size);
    }

    public Engagement edit(UUID id, String title, Instant dueAt, Priority priority) {
        return confirm(get(id).edit(title, dueAt, priority));
    }

    public Engagement complete(UUID id) {
        Engagement completed = repository.save(get(id).complete(clock.instant()));
        events.closed(id);
        return completed;
    }

    public Engagement reopen(UUID id) {
        return confirm(get(id).reopen());
    }

    public void delete(UUID id) {
        if (!repository.deleteById(id)) {
            throw new EngagementNotFoundException(id);
        }
        events.closed(id);
    }

    private Engagement confirm(Engagement engagement) {
        Engagement saved = repository.save(engagement);
        events.confirmed(saved);
        return saved;
    }
}
