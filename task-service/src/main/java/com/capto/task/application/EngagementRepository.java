package com.capto.task.application;

import com.capto.task.domain.Engagement;
import com.capto.task.domain.EngagementStatus;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/** Port implemented by the persistence layer, so the business code does not depend on JPA. */
public interface EngagementRepository {

    /** Fails when the id already exists, whoever the owner is. */
    Engagement add(Engagement engagement);

    Engagement update(Engagement engagement);

    /** Every search is limited to one owner: the engagement of another user is not found. */
    Optional<Engagement> find(UUID id, String ownerId);

    /** Nearest deadline first. A null status returns every engagement. */
    PageResult<Engagement> findAll(String ownerId, EngagementStatus status, int page, int size);

    /** Late engagements that are still open count, otherwise forgetting one would improve the figure. */
    EngagementStatistics statistics(String ownerId, Instant now);

    boolean delete(UUID id, String ownerId);
}
