package com.capto.task.infrastructure.persistence;

import com.capto.task.application.EngagementRepository;
import com.capto.task.application.PageResult;
import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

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
    public Engagement save(Engagement engagement) {
        EngagementEntity entity = repository.findById(engagement.id())
                .map(existing -> {
                    existing.update(engagement);
                    return existing;
                })
                .orElseGet(() -> new EngagementEntity(engagement));
        return repository.save(entity).toDomain();
    }

    @Override
    public Optional<Engagement> findById(UUID id) {
        return repository.findById(id).map(EngagementEntity::toDomain);
    }

    @Override
    public PageResult<Engagement> findAll(EngagementStatus status, int page, int size) {
        PageRequest request = PageRequest.of(page, size, NEAREST_DEADLINE_FIRST);
        Page<EngagementEntity> result = status == null
                ? repository.findAll(request)
                : repository.findByStatus(status, request);
        return new PageResult<>(result.map(EngagementEntity::toDomain).getContent(), page, size,
                result.getTotalElements());
    }

    @Override
    public boolean deleteById(UUID id) {
        return repository.findById(id)
                .map(entity -> {
                    repository.delete(entity);
                    return true;
                })
                .orElse(false);
    }
}
