package com.capto.task.application;

import java.util.UUID;

public class EngagementNotFoundException extends RuntimeException {

    public EngagementNotFoundException(UUID id) {
        super("Engagement " + id + " not found");
    }
}
