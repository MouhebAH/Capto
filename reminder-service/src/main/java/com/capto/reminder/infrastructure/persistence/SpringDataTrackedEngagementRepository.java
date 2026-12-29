package com.capto.reminder.infrastructure.persistence;

import com.capto.reminder.application.PlannedReminder;
import com.capto.reminder.domain.RappelStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SpringDataTrackedEngagementRepository extends JpaRepository<TrackedEngagementEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from TrackedEngagementEntity e where e.engagementId = :engagementId")
    Optional<TrackedEngagementEntity> findForUpdate(UUID engagementId);

    @Query("""
            select r.engagement.engagementId from RappelEntity r
            where r.status = RappelStatus.PLANNED and r.nextAttemptAt <= :now
            order by r.nextAttemptAt
            """)
    Optional<UUID> findNextDue(Instant now, Limit limit);

    @Query("""
            select new com.capto.reminder.application.PlannedReminder(
                r.id, e.engagementId, e.title, e.dueAt, r.sendAt, r.status, r.sentAt)
            from RappelEntity r join r.engagement e
            where e.ownerId = :ownerId and (:status is null or r.status = :status)
            order by r.sendAt, r.id
            """)
    Page<PlannedReminder> findReminders(String ownerId, RappelStatus status, Pageable pageable);
}
