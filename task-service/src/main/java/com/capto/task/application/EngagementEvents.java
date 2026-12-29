package com.capto.task.application;

import com.capto.task.domain.Engagement;

import java.util.UUID;

/** Tells the other services what changed. Must be called in the transaction that saves the change. */
public interface EngagementEvents {

    /** The engagement has to be done, with this title and this deadline. Also used after an edit or a reopening. */
    void confirmed(Engagement engagement, User owner);

    /** The engagement is completed or deleted. */
    void closed(UUID engagementId);
}
