package com.capto.capture.application;

import com.capto.capture.domain.Capture;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface CaptureRepository {

    Capture save(Capture capture);

    /** Every search is limited to one owner: the capture of another user is not found. */
    Optional<Capture> find(UUID id, String ownerId);

    /** Makes concurrent changes to the same capture wait until the current transaction ends. */
    Optional<Capture> findForUpdate(UUID id, String ownerId);

    /** Most recent first. */
    PageResult<Capture> findAll(String ownerId, int page, int size);

    long countCreatedBetween(String ownerId, Instant from, Instant to);

    long countDecidedSuggestions(String ownerId);

    long countSuggestionsAcceptedUnchanged(String ownerId);

    boolean delete(UUID id, String ownerId);
}
