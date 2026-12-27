package com.capto.capture.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;
import java.util.UUID;

interface SpringDataCaptureRepository extends JpaRepository<CaptureEntity, UUID> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CaptureEntity c where c.id = :id")
    Optional<CaptureEntity> findByIdForUpdate(UUID id);
}
