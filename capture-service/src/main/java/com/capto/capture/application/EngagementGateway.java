package com.capto.capture.application;

import com.capto.capture.domain.ExistingEngagement;
import com.capto.capture.domain.Priority;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Access to the engagements owned by task-service. Every method may throw {@link TaskServiceException}. */
public interface EngagementGateway {

    List<ExistingEngagement> findOpen();

    /** Creating the same id twice has no effect the second time. */
    void create(UUID id, String title, Instant dueAt, Priority priority);
}
