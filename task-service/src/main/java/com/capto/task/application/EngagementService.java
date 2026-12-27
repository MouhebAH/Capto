package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Priority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.UnaryOperator;

@Service
@Transactional
public class EngagementService {

    private final EngagementRepository repository;
    private final Clock clock;

    public EngagementService(EngagementRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    /** Creating the same id again returns the stored engagement, so a client can safely retry. */
    public Engagement create(UUID id, String title, Instant dueAt, Priority priority) {
        return repository.findById(id)
                .orElseGet(() -> repository.save(Engagement.open(id, title, dueAt, priority, clock.instant())));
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
        return change(id, engagement -> engagement.edit(title, dueAt, priority));
    }

    public Engagement complete(UUID id) {
        return change(id, engagement -> engagement.complete(clock.instant()));
    }

    public Engagement reopen(UUID id) {
        return change(id, Engagement::reopen);
    }

    public void delete(UUID id) {
        if (!repository.deleteById(id)) {
            throw new EngagementNotFoundException(id);
        }
    }

    private Engagement change(UUID id, UnaryOperator<Engagement> change) {
        return repository.save(change.apply(get(id)));
    }
}
