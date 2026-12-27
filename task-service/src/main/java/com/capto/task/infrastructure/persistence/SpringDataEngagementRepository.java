package com.capto.task.infrastructure.persistence;

import com.capto.task.domain.EngagementStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

interface SpringDataEngagementRepository extends JpaRepository<EngagementEntity, UUID> {

    Page<EngagementEntity> findByStatus(EngagementStatus status, Pageable pageable);
}
