package com.capto.capture.infrastructure.persistence;

import com.capto.capture.application.CaptureRepository;
import com.capto.capture.application.PageResult;
import com.capto.capture.domain.Capture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Repository
@Transactional
class JpaCaptureRepository implements CaptureRepository {

    private static final Sort MOST_RECENT_FIRST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.asc("id"));

    private final SpringDataCaptureRepository repository;

    JpaCaptureRepository(SpringDataCaptureRepository repository) {
        this.repository = repository;
    }

    @Override
    public Capture save(Capture capture) {
        CaptureEntity entity = repository.findById(capture.id())
                .map(existing -> {
                    existing.update(capture);
                    return existing;
                })
                .orElseGet(() -> repository.save(new CaptureEntity(capture)));
        return entity.toDomain();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Capture> find(UUID id, String ownerId) {
        return repository.findByIdAndOwnerId(id, ownerId).map(CaptureEntity::toDomain);
    }

    @Override
    public Optional<Capture> findForUpdate(UUID id, String ownerId) {
        return repository.findForUpdate(id, ownerId).map(CaptureEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Capture> findAll(String ownerId, int page, int size) {
        Page<CaptureEntity> result =
                repository.findByOwnerId(ownerId, PageRequest.of(page, size, MOST_RECENT_FIRST));
        return new PageResult<>(result.map(CaptureEntity::toDomain).getContent(), page, size,
                result.getTotalElements());
    }

    @Override
    @Transactional(readOnly = true)
    public long countCreatedBetween(String ownerId, Instant from, Instant to) {
        return repository.countCreatedBetween(ownerId, from, to);
    }

    @Override
    @Transactional(readOnly = true)
    public long countDecidedSuggestions(String ownerId) {
        return repository.countDecidedSuggestions(ownerId);
    }

    @Override
    @Transactional(readOnly = true)
    public long countSuggestionsAcceptedUnchanged(String ownerId) {
        return repository.countSuggestionsAcceptedUnchanged(ownerId);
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
