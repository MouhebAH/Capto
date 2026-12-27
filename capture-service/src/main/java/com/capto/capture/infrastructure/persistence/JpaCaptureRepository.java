package com.capto.capture.infrastructure.persistence;

import com.capto.capture.application.CaptureRepository;
import com.capto.capture.application.PageResult;
import com.capto.capture.domain.Capture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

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
    public Optional<Capture> findById(UUID id) {
        return repository.findById(id).map(CaptureEntity::toDomain);
    }

    @Override
    public Optional<Capture> findByIdForUpdate(UUID id) {
        return repository.findByIdForUpdate(id).map(CaptureEntity::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Capture> findAll(int page, int size) {
        Page<CaptureEntity> result = repository.findAll(PageRequest.of(page, size, MOST_RECENT_FIRST));
        return new PageResult<>(result.map(CaptureEntity::toDomain).getContent(), page, size,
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
