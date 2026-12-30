package com.capto.capture.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

interface SpringDataCaptureRepository extends JpaRepository<CaptureEntity, UUID> {

    Optional<CaptureEntity> findByIdAndOwnerId(UUID id, String ownerId);

    Page<CaptureEntity> findByOwnerId(String ownerId, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from CaptureEntity c where c.id = :id and c.ownerId = :ownerId")
    Optional<CaptureEntity> findForUpdate(UUID id, String ownerId);

    @Query("""
            select count(c) from CaptureEntity c
            where c.ownerId = :ownerId and c.createdAt >= :from and c.createdAt < :to""")
    long countCreatedBetween(String ownerId, Instant from, Instant to);

    @Query("""
            select count(s) from SuggestionEntity s
            where s.capture.ownerId = :ownerId and s.status <> SuggestionStatus.PENDING""")
    long countDecidedSuggestions(String ownerId);

    @Query("""
            select count(s) from SuggestionEntity s
            where s.capture.ownerId = :ownerId and s.status = SuggestionStatus.ACCEPTED and not s.edited""")
    long countSuggestionsAcceptedUnchanged(String ownerId);
}
