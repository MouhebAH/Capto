package com.capto.task.infrastructure.persistence;

import com.capto.task.domain.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

interface SpringDataEngagementRepository extends JpaRepository<EngagementEntity, UUID> {

    Optional<EngagementEntity> findByIdAndOwnerId(UUID id, String ownerId);

    Page<EngagementEntity> findByOwnerId(String ownerId, Pageable pageable);

    Page<EngagementEntity> findByOwnerIdAndStatus(String ownerId, EngagementStatus status, Pageable pageable);
}
