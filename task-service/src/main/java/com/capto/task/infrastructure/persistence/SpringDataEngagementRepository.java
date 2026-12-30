package com.capto.task.infrastructure.persistence;

import com.capto.task.domain.EngagementStatus;
import com.capto.task.domain.Punctuality;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SpringDataEngagementRepository extends JpaRepository<EngagementEntity, UUID> {

    Optional<EngagementEntity> findByIdAndOwnerId(UUID id, String ownerId);

    Page<EngagementEntity> findByOwnerId(String ownerId, Pageable pageable);

    Page<EngagementEntity> findByOwnerIdAndStatus(String ownerId, EngagementStatus status, Pageable pageable);

    @Query("""
            select new com.capto.task.domain.Punctuality(
                count(e), count(case when e.completedAt <= e.dueAt then 1 end))
            from EngagementEntity e
            where e.ownerId = :ownerId and (e.completedAt is not null or e.dueAt < :now)
            """)
    Punctuality measurePunctuality(String ownerId, Instant now);
}
