package com.capto.task.infrastructure.messaging;

import java.time.Instant;
import java.util.UUID;

record EngagementConfirme(UUID engagementId, String title, Instant dueAt) {
}
