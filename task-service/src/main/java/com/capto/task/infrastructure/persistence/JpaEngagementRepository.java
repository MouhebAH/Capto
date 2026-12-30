package com.capto.task.infrastructure.persistence;

import com.capto.task.application.EngagementRepository;
import com.capto.task.application.EngagementStatistics;
import com.capto.task.application.PageResult;
import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
class JpaEngagementRepository implements EngagementRepository {

    // The id breaks ties, otherwise two equal deadlines could swap between pages.
    private static final Sort NEAREST_DEADLINE_FIRST = Sort.by("dueAt", "id");

    private final SpringDataEngagementRepository repository;

    JpaEngagementRepository(SpringDataEngagementRepository repository) {
        this.repository = repository;
    }

    @Override
    public Engagement add(Engagement engagement) {
        return repository.save(new EngagementEntity(engagement)).toDomain();
    }

    @Override
    public Engagement update(Engagement engagement) {
        EngagementEntity entity = repository.findByIdAndOwnerId(engagement.id(), engagement.ownerId()).orElseThrow();
        entity.update(engagement);
        return entity.toDomain();
    }

    @Override
    public Optional<Engagement> find(UUID id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId).map(EngagementEntity::toDomain);
    }

    @Override
    public PageResult<Engagement> findAll(String ownerId, EngagementStatus status, int page, int size) {
        PageRequest request = PageRequest.of(page, size, NEAREST_DEADLINE_FIRST);
        Page<EngagementEntity> result = status == null
                ? repository.findByOwnerId(ownerId, request)
                : repository.findByOwnerIdAndStatus(ownerId, status, request);
        return new PageResult<>(result.map(EngagementEntity::toDomain).getContent(), page, size,
                result.getTotalElements());
    }

    @Override
    public EngagementStatistics statistics(String ownerId, Instant now) {
        return new EngagementStatistics(repository.countDue(ownerId, now), repository.countOnTime(ownerId));
    }

    @Override
    public boolean delete(UUID id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId)
                .map(entity -> {
                    repository.delete(entity);
                    return true;
                })
                .orElse(false);
    }
}
