package com.capto.reminder.infrastructure.persistence;

import com.capto.reminder.application.PageResult;
import com.capto.reminder.application.PlannedReminder;
import com.capto.reminder.application.TrackedEngagementRepository;
import com.capto.reminder.domain.RappelStatus;
import com.capto.reminder.domain.TrackedEngagement;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
class JpaTrackedEngagementRepository implements TrackedEngagementRepository {

    private final SpringDataTrackedEngagementRepository repository;

    JpaTrackedEngagementRepository(SpringDataTrackedEngagementRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<TrackedEngagement> findForUpdate(UUID engagementId) {
        return repository.findForUpdate(engagementId).map(TrackedEngagementEntity::toDomain);
    }

    @Override
    public Optional<TrackedEngagement> findNextDueForUpdate(Instant now) {
        return repository.findNextDue(now, Limit.of(1)).flatMap(this::findForUpdate);
    }

    @Override
    public void save(TrackedEngagement engagement) {
        repository.findById(engagement.engagementId()).ifPresentOrElse(
                existing -> existing.update(engagement),
                () -> repository.save(new TrackedEngagementEntity(engagement)));
    }

    @Override
    public PageResult<PlannedReminder> findReminders(String ownerId, RappelStatus status, int page, int size) {
        Page<PlannedReminder> result = repository.findReminders(ownerId, status, PageRequest.of(page, size));
        return new PageResult<>(result.getContent(), page, size, result.getTotalElements());
    }
}
