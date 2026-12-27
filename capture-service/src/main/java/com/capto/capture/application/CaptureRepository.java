package com.capto.capture.application;

import com.capto.capture.domain.Capture;

import java.util.Optional;
import java.util.UUID;

public interface CaptureRepository {

    Capture save(Capture capture);

    Optional<Capture> findById(UUID id);

    /** Makes concurrent changes to the same capture wait until the current transaction ends. */
    Optional<Capture> findByIdForUpdate(UUID id);

    /** Most recent first. */
    PageResult<Capture> findAll(int page, int size);

    boolean deleteById(UUID id);
}
