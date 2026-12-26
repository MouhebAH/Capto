package com.capto.task.domain;

import java.util.UUID;

public class EngagementCompletedException extends RuntimeException {

    public EngagementCompletedException(UUID id) {
        super("Engagement " + id + " is completed, reopen it before editing");
    }
}
