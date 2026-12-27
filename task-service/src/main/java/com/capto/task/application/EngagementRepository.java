package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;

import java.util.Optional;
import java.util.UUID;

/** Port implemented by the persistence layer, so the business code does not depend on JPA. */
public interface EngagementRepository {

    Engagement save(Engagement engagement);

    Optional<Engagement> findById(UUID id);

    /** Nearest deadline first. A null status returns every engagement. */
    PageResult<Engagement> findAll(EngagementStatus status, int page, int size);

    boolean deleteById(UUID id);
}
